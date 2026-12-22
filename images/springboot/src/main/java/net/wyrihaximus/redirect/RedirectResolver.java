package net.wyrihaximus.redirect;

import java.net.URI;
import java.util.Optional;

import io.netty.util.NetUtil;

/**
 * Decides where a request goes. The rules run in the order the README documents: {@code hosts} first, then one of the
 * {@code buildin} www rules, and the fallback for everything that is left.
 */
public final class RedirectResolver {
	private static final String WWW = "www.";

	private final RedirectConfig config;
	private final URI fallback;
	private final String fallbackHost;

	public RedirectResolver(RedirectConfig config) {
		this.config = config;
		this.fallback = fallbackLocation(config);
		this.fallbackHost = Authority.of(config.defaultFallbackTarget()).host();
	}

	public Redirect resolve(URI request) {
		Authority from = Authority.of(request);

		return targetHost(from.host())
			.map(to -> new Redirect(from.host(), to, sameRequestOn(to, from.port(), request)))
			.orElseGet(() -> new Redirect(from.host(), fallbackHost, fallback));
	}

	private Optional<String> targetHost(String host) {
		if (host.isEmpty()) {
			return Optional.empty();
		}
		if (config.hosts().containsKey(host)) {
			return Optional.of(config.hosts().get(host));
		}
		// The buildin rules are about domain names, so IP addresses go to the fallback
		if (isIp(host)) {
			return Optional.empty();
		}
		if (config.wwwToNonWww() && host.startsWith(WWW)) {
			return Optional.of(host.substring(WWW.length()));
		}
		if (config.nonWwwToWww() && !host.startsWith(WWW)) {
			return Optional.of(WWW + host);
		}

		return Optional.empty();
	}

	/** The same path and query on another host. Uses the raw parts, so whatever the client escaped stays escaped. */
	private URI sameRequestOn(String host, int port, URI request) {
		StringBuilder location = new StringBuilder(config.enforceHttps() ? "https" : request.getScheme())
			.append("://")
			.append(host);
		// Keep the port, unless it's the default one for the scheme the client used
		if (port != -1 && port != defaultPort(request.getScheme())) {
			location.append(':').append(port);
		}
		location.append(request.getRawPath() == null || request.getRawPath().isEmpty() ? "/" : request.getRawPath());
		if (request.getRawQuery() != null) {
			location.append('?').append(request.getRawQuery());
		}

		return URI.create(location.toString());
	}

	/** The fallback as configured. Only the scheme changes, when HTTPS is enforced. */
	private static URI fallbackLocation(RedirectConfig config) {
		URI target = config.defaultFallbackTarget();
		if (!config.enforceHttps()) {
			return target;
		}

		// Swap the scheme in the text, so the rest of the URL stays exactly as written
		return URI.create("https" + target.toString().substring(target.getScheme().length()));
	}

	private static int defaultPort(String scheme) {
		return "https".equalsIgnoreCase(scheme) ? 443 : 80;
	}

	private static boolean isIp(String host) {
		// A Host header only carries an IPv6 address in brackets, so a leading [ is enough
		return host.startsWith("[") || NetUtil.isValidIpV4Address(host);
	}
}
