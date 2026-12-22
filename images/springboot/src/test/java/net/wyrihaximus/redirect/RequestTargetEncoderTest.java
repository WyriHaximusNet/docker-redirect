package net.wyrihaximus.redirect;

import java.net.URI;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RequestTargetEncoderTest {
	static Stream<Arguments> targets() {
		return Stream.of(
			Arguments.of("/a/b?c=d&e=f;g", "/a/b?c=d&e=f;g"),
			Arguments.of("/a%20b?c=d%26e", "/a%20b?c=d%26e"),
			Arguments.of("/~user/(x)*!$+,:@'", "/~user/(x)*!$+,:@'"),
			Arguments.of("/a?q=a|b", "/a?q=a%7Cb"),
			Arguments.of("/promo?discount=50%", "/promo?discount=50%25"),
			Arguments.of("/50%zz", "/50%25zz"),
			Arguments.of("/{x}^`", "/%7Bx%7D%5E%60"),
			Arguments.of("/a[1]", "/a%5B1%5D"),
			Arguments.of("/\"<a>\"\\", "/%22%3Ca%3E%22%5C"),
			Arguments.of("/a#b", "/a%23b"),
			// Netty hands over each byte of the request line as one character, so this is the byte 0xE9
			Arguments.of("/café", "/caf%E9")
		);
	}

	@ParameterizedTest
	@MethodSource("targets")
	void encodesWhatJavaRefuses(String target, String encoded) {
		assertEquals(encoded, RequestTargetEncoder.encode(target));
		assertDoesNotThrow(() -> new URI("http://example.com" + RequestTargetEncoder.encode(target)));
	}
}
