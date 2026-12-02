package com.example.ratelimiter.service.ratelimit;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.hc.client5.http.DnsResolver;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.server.ResponseStatusException;

class UpstreamForwarderTest {
	@Test
	void forwardsMethodPathQueryBodyAndContentTypeWithoutFollowingRedirects() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		AtomicInteger redirected = new AtomicInteger();
		server.createContext("/base/items", exchange -> {
			String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			String result = exchange.getRequestMethod() + " " + exchange.getRequestURI() + " " + body + " "
				+ exchange.getRequestHeaders().getFirst("Content-Type") + " "
				+ exchange.getRequestHeaders().getFirst("X-API-Key");
			byte[] response = result.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "text/plain");
			exchange.sendResponseHeaders(201, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		server.createContext("/base/redirect", exchange -> {
			exchange.getResponseHeaders().set("Location", "/secret");
			exchange.sendResponseHeaders(302, -1);
			exchange.close();
		});
		server.createContext("/secret", exchange -> {
			redirected.incrementAndGet();
			exchange.sendResponseHeaders(200, -1);
			exchange.close();
		});
		server.start();
		DnsResolver localResolver = new DnsResolver() {
			public InetAddress[] resolve(String host) throws java.net.UnknownHostException {
				return new InetAddress[] {InetAddress.getByName("127.0.0.1")};
			}
			public String resolveCanonicalHostname(String host) { return host; }
		};
		UpstreamForwarder forwarder = new UpstreamForwarder(localResolver);
		try {
			String target = "http://example.test:" + server.getAddress().getPort() + "/base";
			HttpHeaders quota = new HttpHeaders();
			quota.set("X-RateLimit-Remaining", "4");
			var result = forwarder.forward(target, "/items", "x=1", "POST", "application/json",
				"text/plain", "{}".getBytes(StandardCharsets.UTF_8), quota);
			assertEquals(201, result.getStatusCode().value());
			assertEquals("POST /base/items?x=1 {} application/json null", new String(result.getBody(), StandardCharsets.UTF_8));
			assertEquals("4", result.getHeaders().getFirst("X-RateLimit-Remaining"));
			assertEquals("text/plain", result.getHeaders().getFirst("Content-Type"));
			assertEquals(302, forwarder.forward(target, "/redirect", null, "GET", null, null,
				new byte[0], new HttpHeaders()).getStatusCode().value());
			assertEquals(0, redirected.get());
		} finally {
			forwarder.close();
			server.stop(0);
		}
	}

	@Test
	void restrictsTargetsAndPrivateAddresses() throws Exception {
		for (String target : new String[] {"http://127.0.0.1", "http://localhost", "http://user@example.com", "file://example.com/a", "http://example.com/?q=x"}) {
			assertThrows(ResponseStatusException.class, () -> UpstreamForwarder.targetUri(target, "/x", null), target);
		}
		assertThrows(ResponseStatusException.class, () -> UpstreamForwarder.targetUri("https://example.com", "/%2e%2e/x", null));
		for (String ip : new String[] {"127.0.0.1", "10.0.0.1", "169.254.169.254", "100.64.0.1", "192.168.1.1", "198.18.0.1", "::1"}) {
			assertFalse(UpstreamForwarder.isPublicIpv4(InetAddress.getByName(ip)), ip);
		}
		assertTrue(UpstreamForwarder.isPublicIpv4(InetAddress.getByName("8.8.8.8")));
		assertThrows(java.net.UnknownHostException.class, () -> UpstreamForwarder.publicResolver().resolve("127.0.0.1"));
		assertThrows(UpstreamForwarder.BodyTooLargeException.class,
			() -> UpstreamForwarder.readBounded(new java.io.ByteArrayInputStream(new byte[UpstreamForwarder.MAX_BODY + 1])));
	}
}
