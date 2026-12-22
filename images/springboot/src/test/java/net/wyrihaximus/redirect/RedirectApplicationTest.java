package net.wyrihaximus.redirect;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
	webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
	properties = {"redirect.config=classpath:config.yaml", "redirect.metrics-port=0"}
)
@AutoConfigureWebTestClient
class RedirectApplicationTest {
	@Autowired
	private WebTestClient client;

	@Autowired
	private MetricsServer metrics;

	@LocalServerPort
	private int port;

	@Test
	void redirectsEveryMethodAndPath() {
		for (HttpMethod method : new HttpMethod[] {HttpMethod.GET, HttpMethod.HEAD, HttpMethod.POST, HttpMethod.DELETE}) {
			client.method(method).uri("/some/path?query=1").header("Host", "example.com").exchange()
				.expectStatus().isEqualTo(301)
				.expectHeader().valueEquals("Location", "https://www.example.com/some/path?query=1");
		}
	}

	@Test
	void redirectsPathsSpringWouldOtherwiseAnswerItself() {
		for (String path : new String[] {"/actuator", "/actuator/health", "/actuator/prometheus"}) {
			client.get().uri(path).header("Host", "example.com").exchange()
				.expectStatus().isEqualTo(301)
				.expectHeader().valueEquals("Location", "https://www.example.com" + path);
		}
	}

	@Test
	void redirectsCorsPreflightRequests() {
		client.options().uri("/a").header("Host", "example.com")
			.header("Origin", "https://other.example.org")
			.header("Access-Control-Request-Method", "POST")
			.exchange()
			.expectStatus().isEqualTo(301)
			.expectHeader().valueEquals("Location", "https://www.example.com/a");
	}

	@Test
	void redirectsHostsJavaDoesNotConsiderValid() {
		client.get().uri("/a").header("Host", "my_app.example.com").exchange()
			.expectStatus().isEqualTo(301)
			.expectHeader().valueEquals("Location", "https://www.my_app.example.com/a");
	}

	@Test
	void redirectsCharactersBrowsersLeaveUnencoded() throws IOException {
		assertEquals(
			"301 https://www.example.com/a?q=a%7Cb&p=50%25&f=%7Bx%7D",
			rawRequest("GET /a?q=a|b&p=50%&f={x} HTTP/1.1")
		);
	}

	@Test
	void redirectsLongUrls() throws IOException {
		String query = "q=" + "a".repeat(6000);

		assertEquals("301 https://www.example.com/?" + query, rawRequest("GET /?" + query + " HTTP/1.1"));
	}

	@Test
	void countsRedirectsOnTheMetricsPort() {
		client.get().uri("/").header("Host", "counted.example.com").exchange().expectStatus().isEqualTo(301);

		String body = WebTestClient.bindToServer().baseUrl("http://localhost:" + metrics.port()).build()
			.get().uri("/whatever").exchange()
			.expectStatus().isOk()
			.expectBody(String.class).returnResult().getResponseBody();

		assertTrue(
			body.contains("http_requests_total{fromHost=\"counted.example.com\",method=\"GET\",toHost=\"new.example.com\"} 1.0"),
			body
		);
	}

	/** Sends the request line as is, which WebTestClient won't, and returns the status and Location. */
	private String rawRequest(String requestLine) throws IOException {
		try (Socket socket = new Socket("localhost", port)) {
			socket.getOutputStream().write(
				(requestLine + "\r\nHost: example.com\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1)
			);
			BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1));
			String status = reader.readLine().split(" ")[1];
			String location = "";
			for (String line = reader.readLine(); line != null && !line.isEmpty(); line = reader.readLine()) {
				if (line.toLowerCase(Locale.ROOT).startsWith("location:")) {
					location = line.substring("location:".length()).trim();
				}
			}

			return status + " " + location;
		}
	}
}
