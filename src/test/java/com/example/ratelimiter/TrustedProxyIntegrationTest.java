package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
	"app.client-ip.mode=vercel",
	"app.vercel.origin-secret=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
})
class TrustedProxyIntegrationTest extends TestSecurityProperties {
	@LocalServerPort
	private int port;

	@Test
	void guestCreationUsesVerifiedIpAndBlocksDirectRequests() throws Exception {
		var client = HttpClient.newHttpClient();
		URI url = URI.create("http://localhost:" + port + "/api/auth/guest");
		var direct = HttpRequest.newBuilder(url).POST(HttpRequest.BodyPublishers.noBody()).build();
		assertEquals(403, client.send(direct, HttpResponse.BodyHandlers.ofString()).statusCode());

		for (int i = 0; i < 6; i++) {
			assertEquals(i < 5 ? 200 : 429, guest(client, url, "192.0.2.10"));
		}
		assertEquals(200, guest(client, url, "192.0.2.11"));
	}

	private int guest(HttpClient client, URI url, String address) throws Exception {
		var request = HttpRequest.newBuilder(url)
			.header("X-Origin-Secret", "a".repeat(43))
			.header("X-Vercel-Forwarded-For", address)
			.header("X-Forwarded-For", "203.0.113.99")
			.POST(HttpRequest.BodyPublishers.noBody()).build();
		return client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
	}
}
