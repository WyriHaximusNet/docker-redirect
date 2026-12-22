package net.wyrihaximus.redirect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

// The @Bean methods never call each other, so Spring doesn't need to proxy this class
@SpringBootApplication(proxyBeanMethods = false)
@EnableConfigurationProperties(RedirectProperties.class)
public class RedirectApplication {
	public static void main(String[] args) {
		SpringApplication.run(RedirectApplication.class, args);
	}

	// RedirectConfig and RedirectResolver have no Spring annotations, so their tests build them with new
	@Bean
	RedirectConfig redirectConfig(RedirectProperties properties) {
		return RedirectConfig.load(properties.config());
	}

	@Bean
	RedirectResolver redirectResolver(RedirectConfig config) {
		return new RedirectResolver(config);
	}

	@Bean
	RouterFunction<ServerResponse> everythingRedirects(RedirectHandler handler) {
		return RouterFunctions.route(RequestPredicates.all(), handler::redirect);
	}
}
