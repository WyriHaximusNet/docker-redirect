package net.wyrihaximus.redirect;

import java.time.Duration;

import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Serves the metrics on their own port, whatever the path, so the port that faces the world only does redirects. A
 * plain Reactor Netty server, because the actuator's management port only serves them under /actuator/prometheus.
 */
@Component
public class MetricsServer implements SmartLifecycle {
	private static final String CONTENT_TYPE = "text/plain; version=0.0.4; charset=utf-8";

	private final PrometheusMeterRegistry registry;
	private final int port;
	private volatile DisposableServer server;

	public MetricsServer(PrometheusMeterRegistry registry, RedirectProperties properties) {
		this.registry = registry;
		this.port = properties.metricsPort();
	}

	@Override
	public void start() {
		server = HttpServer.create()
			.port(port)
			// The same as server.netty.idle-timeout for the redirect port
			.idleTimeout(Duration.ofSeconds(75))
			.handle((request, response) -> response
				.header("Content-Type", CONTENT_TYPE)
				.sendString(Mono.fromSupplier(registry::scrape)))
			.bindNow();
	}

	@Override
	public void stop() {
		server.disposeNow();
		server = null;
	}

	@Override
	public boolean isRunning() {
		return server != null;
	}

	/** The port it really listens on, for the tests that ask for port 0. */
	int port() {
		return server.port();
	}
}
