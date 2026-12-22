package net.wyrihaximus.redirect;

import java.net.URI;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RedirectResolverTest {
	private static final URI FALLBACK = URI.create("http://fallback.example.com/");
	private static final Map<String, String> HOSTS = Map.of(
		"old.example.com", "new.example.com",
		"127.0.0.1", "local.example.com",
		"[::1]", "local.example.com"
	);

	@ParameterizedTest
	@CsvSource({
		"http://example.com/,                     http://www.example.com/",
		"http://example.com,                      http://www.example.com/",
		"http://example.com:7132/a%20b?c=d%26e,   http://www.example.com:7132/a%20b?c=d%26e",
		"http://example.com:80/,                  http://www.example.com/",
		"http://EXAMPLE.com/,                     http://www.example.com/",
		"http://sub.www.example.com/,             http://www.sub.www.example.com/",
		"http://my_app.example.com:7132/a,        http://www.my_app.example.com:7132/a",
		"http://old.example.com/a,                http://new.example.com/a",
		"http://www.example.com/a,                http://fallback.example.com/",
		"http://WWW.example.com/a,                http://fallback.example.com/",
		"http://127.0.0.1:7132/a,                 http://local.example.com:7132/a",
		"http://[::1]:7132/a,                     http://local.example.com:7132/a",
		"http://10.0.0.1:7132/a,                  http://fallback.example.com/",
		"http://[::2]:7132/a,                     http://fallback.example.com/",
		"http://a%20b/x,                          http://fallback.example.com/",
		"http://exa%7Cmple.com:7132/x,            http://fallback.example.com/",
		"/a,                                      http://fallback.example.com/",
	})
	void withNonWwwToWww(URI request, URI location) {
		RedirectResolver resolver = new RedirectResolver(new RedirectConfig(FALLBACK, false, false, true, HOSTS));

		assertEquals(location, resolver.resolve(request).location());
	}

	@ParameterizedTest
	@CsvSource({
		"http://www.example.com/a?b,  http://example.com/a?b",
		"http://old.example.com/a,    http://new.example.com/a",
		"http://example.com/a,        http://fallback.example.com/",
	})
	void withWwwToNonWww(URI request, URI location) {
		RedirectResolver resolver = new RedirectResolver(new RedirectConfig(FALLBACK, false, true, false, HOSTS));

		assertEquals(location, resolver.resolve(request).location());
	}

	@ParameterizedTest
	@CsvSource({
		"http://old.example.com:7132/a,  https://new.example.com:7132/a",
		"http://old.example.com:80/a,    https://new.example.com/a",
		"http://example.com/a,           https://fallback.example.com/",
	})
	void withEnforceHttps(URI request, URI location) {
		RedirectResolver resolver = new RedirectResolver(new RedirectConfig(FALLBACK, true, false, false, HOSTS));

		assertEquals(location, resolver.resolve(request).location());
	}

	@ParameterizedTest
	@CsvSource({
		"http://OLD.example.com:7132/a,  old.example.com,     new.example.com",
		"http://my_app.example.com/,     my_app.example.com,  fallback.example.com",
		"/a,                             '',                  fallback.example.com",
		"http://a%20b/x,                 '',                  fallback.example.com",
	})
	void remembersBothHostsForTheMetrics(URI request, String fromHost, String toHost) {
		RedirectResolver resolver = new RedirectResolver(new RedirectConfig(FALLBACK, true, false, false, HOSTS));

		Redirect redirect = resolver.resolve(request);

		assertEquals(fromHost, redirect.fromHost());
		assertEquals(toHost, redirect.toHost());
	}

	@Test
	void acceptsAFallbackJavaDoesNotConsiderValid() {
		RedirectResolver resolver = new RedirectResolver(
			new RedirectConfig(URI.create("http://my_blog.example.com/"), true, false, false, HOSTS)
		);

		Redirect redirect = resolver.resolve(URI.create("/a"));

		assertEquals(URI.create("https://my_blog.example.com/"), redirect.location());
		assertEquals("my_blog.example.com", redirect.toHost());
	}

	@Test
	void keepsThePathOfTheFallback() {
		RedirectResolver resolver = new RedirectResolver(
			new RedirectConfig(URI.create("http://fallback.example.com/somewhere?x=1"), true, false, false, HOSTS)
		);

		assertEquals(URI.create("https://fallback.example.com/somewhere?x=1"), resolver.resolve(URI.create("/a")).location());
	}
}
