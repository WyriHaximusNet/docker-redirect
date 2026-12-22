package net.wyrihaximus.redirect;

import java.util.HexFormat;

import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.codec.http.HttpRequest;
import reactor.netty.NettyPipeline;
import reactor.netty.http.server.HttpServer;

import org.springframework.boot.reactor.netty.NettyServerCustomizer;
import org.springframework.stereotype.Component;

/**
 * Percent-encodes every character in the request target that {@link java.net.URI} refuses. Browsers send some of those
 * as they are, such as {@code | { } ^} in a query and a {@code %} that isn't followed by two hex digits. Spring turns
 * every request into a {@link java.net.URI}, and answers 400 before any handler runs when that fails. The ReactPHP
 * image encodes the same characters. Only HTTP/1.1 is covered, the only protocol this image speaks.
 */
@Component
public class RequestTargetEncoder implements NettyServerCustomizer {
	/** Kept as they are, next to letters and digits: java.net.URI accepts these in both a path and a query. */
	private static final String ALLOWED = "-_.!~*'();/?:@&=+$,";
	private static final HexFormat HEX = HexFormat.of().withUpperCase();
	private static final ChannelHandler HANDLER = new Handler();

	@Override
	public HttpServer apply(HttpServer server) {
		return server.doOnChannelInit((observer, channel, address) -> {
			// Right after Netty's HTTP/1.1 decoder, so the target is fixed before Spring turns it into a URI
			if (channel.pipeline().get(NettyPipeline.HttpCodec) != null) {
				channel.pipeline().addAfter(NettyPipeline.HttpCodec, "requestTargetEncoder", HANDLER);
			}
		});
	}

	static String encode(String target) {
		StringBuilder encoded = new StringBuilder(target.length());
		for (int i = 0; i < target.length(); i++) {
			char character = target.charAt(i);
			if (isAllowed(character) || (character == '%' && isEscape(target, i))) {
				encoded.append(character);
			} else {
				// Netty turns every byte of the request line into one character, so the character is the byte
				encoded.append('%').append(HEX.toHexDigits((byte) character));
			}
		}

		return encoded.toString();
	}

	private static boolean isAllowed(char character) {
		return (character >= 'a' && character <= 'z')
			|| (character >= 'A' && character <= 'Z')
			|| (character >= '0' && character <= '9')
			|| ALLOWED.indexOf(character) != -1;
	}

	private static boolean isEscape(String target, int percent) {
		return percent + 2 < target.length()
			&& HexFormat.isHexDigit(target.charAt(percent + 1))
			&& HexFormat.isHexDigit(target.charAt(percent + 2));
	}

	/** Keeps no state, so one instance serves every connection. */
	@ChannelHandler.Sharable
	private static final class Handler extends ChannelInboundHandlerAdapter {
		@Override
		public void channelRead(ChannelHandlerContext context, Object message) {
			if (message instanceof HttpRequest request) {
				request.setUri(encode(request.uri()));
			}
			context.fireChannelRead(message);
		}
	}
}
