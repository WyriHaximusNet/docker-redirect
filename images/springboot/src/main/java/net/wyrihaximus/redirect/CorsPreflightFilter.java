package net.wyrihaximus.redirect;

import reactor.core.publisher.Mono;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.reactive.CorsUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

/**
 * WebFlux answers CORS preflight requests (OPTIONS with Origin and Access-Control-Request-Method headers) itself with
 * an empty 200, before the router runs. This server has no CORS rules and redirects every request, so it hides the
 * Access-Control-Request-Method header from WebFlux and the request gets its 301 like any other.
 */
@Component
public class CorsPreflightFilter implements WebFilter {
	@Override
	public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
		if (!CorsUtils.isPreFlightRequest(exchange.getRequest())) {
			return chain.filter(exchange);
		}

		return chain.filter(exchange.mutate()
			.request(request -> request.headers(headers -> headers.remove(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD)))
			.build());
	}
}
