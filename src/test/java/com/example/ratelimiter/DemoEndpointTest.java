package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DemoEndpointTest extends TestSecurityProperties {

	@LocalServerPort
	private int port;

	@Test
	void weatherEndpointIsAccessibleWithoutAuthentication() throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
			.uri(URI.create("http://localhost:" + port + "/api/demo/weather"))
			.GET()
			.build();
		HttpResponse<String> response = HttpClient.newHttpClient()
			.send(request, HttpResponse.BodyHandlers.ofString());

		assertEquals(200, response.statusCode());
		assertTrue(response.headers().firstValue("Content-Type").orElse("").contains("application/json"));
		assertTrue(response.body().contains("\"city\":\"London\""));
		assertTrue(response.body().contains("\"temperatureC\":18"));
	}

	@Test
	void corsAllowsOnlyConfiguredOriginsIncludingPreflight() throws Exception {
		var client = HttpClient.newHttpClient();
		for (String origin : new String[] { "https://console.example.com", "https://attacker.example.com" }) {
			for (String path : new String[] { "/api/auth/guest", "/api/applications", "/api/gateway/demo/weather" }) {
				var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
					.header("Origin", origin)
					.header("Access-Control-Request-Method", "POST")
					.header("Access-Control-Request-Headers", "authorization,content-type,x-api-key")
					.method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build();
				var response = client.send(request, HttpResponse.BodyHandlers.ofString());
				if (origin.equals("https://console.example.com")) {
					assertEquals(200, response.statusCode());
					assertEquals(origin, response.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
				} else {
					assertEquals(403, response.statusCode());
					assertTrue(response.headers().firstValue("Access-Control-Allow-Origin").isEmpty());
				}
			}
		}
		var direct = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/demo/weather"))
			.header("Origin", "https://console.example.com").GET().build();
		var response = client.send(direct, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, response.statusCode());
		assertEquals("https://console.example.com", response.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
		assertTrue(response.headers().firstValue("Access-Control-Expose-Headers").orElse("").contains("X-RateLimit-Remaining"));
	}
}
