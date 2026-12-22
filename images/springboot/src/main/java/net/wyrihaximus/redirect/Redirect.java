package net.wyrihaximus.redirect;

import java.net.URI;

/**
 * Where a request came in, and where it has to go.
 *
 * @param fromHost The host the client asked for, empty when it sent none
 * @param toHost The host the client is sent to
 * @param location The full URL the client is sent to
 */
public record Redirect(String fromHost, String toHost, URI location) {
}
