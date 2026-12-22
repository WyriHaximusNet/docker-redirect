package net.wyrihaximus.redirect;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * The configuration file every image in this repository shares.
 *
 * <p>Read with SnakeYAML instead of Spring's own configuration binding. The file is shared with the other images and has
 * no Spring prefix, so binding it would mix keys like {@code hosts} and {@code enforceHttps} into Spring's own
 * properties. Spring's binder also reads a quoted {@code "[::1]"} key as bracket notation and turns it into {@code ::1}.
 */
public record RedirectConfig(
	URI defaultFallbackTarget,
	boolean enforceHttps,
	boolean wwwToNonWww,
	boolean nonWwwToWww,
	Map<String, String> hosts
) {
	public RedirectConfig {
		if (defaultFallbackTarget == null || !isHttp(defaultFallbackTarget.getScheme())
			|| Authority.of(defaultFallbackTarget).host().isEmpty()) {
			throw new IllegalArgumentException("defaultFallbackTarget must be a full http or https URL, for example https://www.example.com/");
		}
		if (wwwToNonWww && nonWwwToWww) {
			throw new IllegalArgumentException("wwwToNonWww and nonWwwToWww can't both be enabled at the same time!");
		}
		hosts.forEach((from, to) -> {
			if (!Authority.isHostName(to.toLowerCase(Locale.ROOT))) {
				throw new IllegalArgumentException("hosts: " + from + " has to go to a host name, not " + to);
			}
		});
		hosts = Map.copyOf(hosts);
	}

	public static RedirectConfig load(Path path) {
		try (Reader reader = Files.newBufferedReader(path)) {
			return parse(new Yaml(new SafeConstructor(new LoaderOptions())).load(reader));
		} catch (IOException exception) {
			throw new IllegalArgumentException("Can't read the configuration file " + path, exception);
		}
	}

	private static RedirectConfig parse(Object document) {
		Map<?, ?> root = section(document, "the configuration file");
		Map<?, ?> buildin = section(root.get("buildin"), "buildin");

		Map<String, String> hosts = new HashMap<>();
		section(root.get("hosts"), "hosts").forEach((from, to) -> {
			if (from == null || to == null) {
				throw new IllegalArgumentException("hosts: every entry needs a host name to go to, " + from + " has none");
			}
			hosts.put(from.toString().toLowerCase(Locale.ROOT), to.toString());
		});

		Object fallback = root.get("defaultFallbackTarget");

		return new RedirectConfig(
			fallback == null ? null : URI.create(fallback.toString()),
			Boolean.TRUE.equals(root.get("enforceHttps")),
			Boolean.TRUE.equals(buildin.get("wwwToNonWww")),
			Boolean.TRUE.equals(buildin.get("nonWwwToWww")),
			hosts
		);
	}

	private static boolean isHttp(String scheme) {
		return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
	}

	private static Map<?, ?> section(Object value, String name) {
		return switch (value) {
			case null -> Map.of();
			case Map<?, ?> map -> map;
			default -> throw new IllegalArgumentException(name + " must be a mapping of keys to values");
		};
	}
}
