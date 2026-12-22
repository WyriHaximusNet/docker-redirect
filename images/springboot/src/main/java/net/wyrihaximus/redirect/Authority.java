package net.wyrihaximus.redirect;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The host and port of a URL. Split by hand, because java.net.URI has no host for names with an underscore in them,
 * such as my_app.example.com.
 *
 * @param host Lower case, and IPv6 addresses keep their brackets like the keys under hosts. Empty when there is no
 *             host, or when it isn't a host name, like "a b".
 * @param port -1 when there is none
 */
record Authority(String host, int port) {
	/** A host name, underscores included, or an IPv6 address in brackets. */
	private static final Pattern HOST = Pattern.compile("[a-z0-9_.-]+|\\[[0-9a-f:.]+]");
	/** At most 5 digits, so Integer.parseInt can't overflow. */
	private static final Pattern PORT = Pattern.compile(":[0-9]{1,5}");

	static Authority of(URI uri) {
		String authority = uri.getRawAuthority() == null ? "" : uri.getRawAuthority();
		int hostEnd = hostEnd(authority);
		String host = authority.substring(0, hostEnd).toLowerCase(Locale.ROOT);
		String port = authority.substring(hostEnd);

		return new Authority(
			isHostName(host) ? host : "",
			PORT.matcher(port).matches() ? Integer.parseInt(port.substring(1)) : -1
		);
	}

	static boolean isHostName(String host) {
		return HOST.matcher(host).matches();
	}

	/** Where the host ends and the port starts. */
	private static int hostEnd(String authority) {
		if (authority.startsWith("[")) {
			int bracket = authority.indexOf(']');

			return bracket == -1 ? authority.length() : bracket + 1;
		}

		int colon = authority.lastIndexOf(':');

		return colon == -1 ? authority.length() : colon;
	}
}
