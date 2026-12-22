package net.wyrihaximus.redirect;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedirectConfigTest {
	@TempDir
	private Path directory;

	@Test
	void readsEveryOption() throws IOException {
		RedirectConfig config = load("""
			defaultFallbackTarget: https://blog.example.com/
			enforceHttps: true
			buildin:
			  wwwToNonWww: false
			  nonWwwToWww: true
			hosts:
			  Old.example.com: new.example.com
			  "[::1]": local.example.com
			""");

		assertEquals(URI.create("https://blog.example.com/"), config.defaultFallbackTarget());
		assertTrue(config.enforceHttps());
		assertFalse(config.wwwToNonWww());
		assertTrue(config.nonWwwToWww());
		assertEquals(Map.of("old.example.com", "new.example.com", "[::1]", "local.example.com"), config.hosts());
	}

	@Test
	void hostsAndHttpsAreOptional() throws IOException {
		RedirectConfig config = load("defaultFallbackTarget: https://blog.example.com/");

		assertFalse(config.enforceHttps());
		assertEquals(Map.of(), config.hosts());
	}

	@Test
	void refusesBothWwwRules() {
		assertThrows(IllegalArgumentException.class, () -> load("""
			defaultFallbackTarget: https://blog.example.com/
			buildin:
			  wwwToNonWww: true
			  nonWwwToWww: true
			"""));
	}

	@Test
	void refusesAConfigurationWithoutFallback() {
		assertThrows(IllegalArgumentException.class, () -> load("enforceHttps: true"));
		assertThrows(IllegalArgumentException.class, () -> load(""));
		assertThrows(IllegalArgumentException.class, () -> load("defaultFallbackTarget: blog.example.com"));
		assertThrows(IllegalArgumentException.class, () -> load("defaultFallbackTarget: //blog.example.com/"));
		assertThrows(IllegalArgumentException.class, () -> load("defaultFallbackTarget: ftp://blog.example.com/"));
	}

	@Test
	void acceptsAFallbackWithAnUnderscore() throws IOException {
		assertEquals(
			URI.create("https://my_blog.example.com/"),
			load("defaultFallbackTarget: https://my_blog.example.com/").defaultFallbackTarget()
		);
	}

	@Test
	void refusesAHostThatGoesNowhereUseful() {
		assertThrows(IllegalArgumentException.class, () -> load("""
			defaultFallbackTarget: https://blog.example.com/
			hosts:
			  old.example.com: new example.com
			"""));
		assertThrows(IllegalArgumentException.class, () -> load("""
			defaultFallbackTarget: https://blog.example.com/
			hosts:
			  old.example.com: https://new.example.com
			"""));
	}

	@Test
	void refusesAHostWithoutTarget() {
		assertThrows(IllegalArgumentException.class, () -> load("""
			defaultFallbackTarget: https://blog.example.com/
			hosts:
			  old.example.com:
			"""));
	}

	@Test
	void refusesAMissingFile() {
		assertThrows(IllegalArgumentException.class, () -> RedirectConfig.load(directory.resolve("nope.yaml")));
	}

	private RedirectConfig load(String yaml) throws IOException {
		return RedirectConfig.load(Files.writeString(directory.resolve("config.yaml"), yaml));
	}
}
