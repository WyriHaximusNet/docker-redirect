package net.wyrihaximus.redirect;

import java.net.URI;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import reactor.core.publisher.Mono;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;

@Component
public class RedirectHandler {
	private static final URI NO_HOST = URI.create("/");

	private final RedirectResolver resolver;
	private final Meter.MeterProvider<Counter> requests;

	public RedirectHandler(RedirectResolver resolver, MeterRegistry registry) {
		this.resolver = resolver;
		// The Prometheus registry turns this name into http_requests_total
		this.requests = Counter.builder("http.requests")
			.description("The amount of requests handled per host, HTTP method, and host the client was redirected to")
			.withRegistry(registry);
	}

	Mono<ServerResponse> redirect(ServerRequest request) {
		// Without a Host header Reactor Netty fills in "localhost", and that isn't where the client wanted to go
		URI uri = request.headers().firstHeader(HttpHeaders.HOST) == null ? NO_HOST : request.uri();
		Redirect redirect = resolver.resolve(uri);
		requests.withTags(
			"fromHost", redirect.fromHost(),
			"method", request.method().name(),
			"toHost", redirect.toHost()
		).increment();

		return ServerResponse.status(HttpStatus.MOVED_PERMANENTLY).location(redirect.location()).build();
	}
}
