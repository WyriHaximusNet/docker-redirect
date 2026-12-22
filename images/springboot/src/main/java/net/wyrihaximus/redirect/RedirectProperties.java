package net.wyrihaximus.redirect;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the image itself, from application.properties, environment variables or the command line.
 *
 * @param config Where the redirect configuration file lives
 * @param metricsPort The port that serves the metrics
 */
@ConfigurationProperties("redirect")
public record RedirectProperties(Path config, int metricsPort) {
}
