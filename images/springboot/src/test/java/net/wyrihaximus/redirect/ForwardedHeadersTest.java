package net.wyrihaximus.redirect;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * On Kubernetes Spring Boot trusts X-Forwarded-* headers by default. The other images only look at the Host header,
 * so this one has to as well, wherever it runs.
 */
@SpringBootTest(
	webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
	properties = {"redirect.config=classpath:config.yaml", "redirect.metrics-port=0", "spring.main.cloud-platform=kubernetes"}
)
@AutoConfigureWebTestClient
class ForwardedHeadersTest {
	@Autowired
	private WebTestClient client;

	@Test
	void ignoresForwardedHeadersOnKubernetes() {
		client.get().uri("/a").header("Host", "example.com")
			.header("X-Forwarded-Host", "evil.example")
			.header("X-Forwarded-Proto", "https")
			.header("X-Forwarded-Port", "8443")
			.header("Forwarded", "host=evil.example;proto=https")
			.exchange()
			.expectStatus().isEqualTo(301)
			.expectHeader().valueEquals("Location", "https://www.example.com/a");
	}
}
