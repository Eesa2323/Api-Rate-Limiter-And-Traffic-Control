package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;

class ServerRestartTest {
	@TempDir Path temp;
	private final HttpClient client = HttpClient.newHttpClient();

	private ServletWebServerApplicationContext start() {
		return (ServletWebServerApplicationContext) SpringApplication.run(RateLimiterApplication.class,
			"--server.port=0", "--spring.datasource.url=jdbc:h2:file:" + temp.resolve("application"),
			"--spring.jpa.hibernate.ddl-auto=update", "--app.jwt.secret=" + TestSecurityProperties.SECRET);
	}

	private HttpResponse<String> send(int port, String path, String method, String body, String credential, boolean key) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
			.header("Content-Type", "application/json");
		if (credential != null) request.header(key ? "X-API-Key" : "Authorization", key ? credential : "Bearer " + credential);
		return client.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
			: HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private String field(String json, String name) {
		var match = Pattern.compile("\"" + name + "\"\\s*:\\s*(?:\"([^\"]+)\"|(\\d+))").matcher(json);
		assertTrue(match.find(), json);
		return match.group(1) != null ? match.group(1) : match.group(2);
	}

	@Test
	void workspaceLimitsBansAndTelemetrySurviveServerRestart() throws Exception {
		String token;
		String key;
		String appId;
		try (var server = start()) {
			int port = server.getWebServer().getPort();
			var guest = send(port, "/api/auth/guest", "POST", null, null, false);
			assertEquals(200, guest.statusCode(), guest.body());
			token = field(guest.body(), "token");
			var setup = send(port, "/api/demo/setup", "POST", null, token, false);
			assertEquals(200, setup.statusCode(), setup.body());
			appId = field(setup.body(), "applicationId");
			key = field(setup.body(), "rawKey");
			for (int i = 0; i < 5; i++)
				assertEquals(200, send(port, "/api/playground/request?endpoint=%2Fweather", "POST", null, key, true).statusCode());
			assertEquals(200, send(port, "/api/applications/" + appId + "/ip-ban", "POST",
				"{\"ip\":\"192.0.2.1\",\"durationSeconds\":300}", token, false).statusCode());
		}
		try (var server = start()) {
			int port = server.getWebServer().getPort();
			var apps = send(port, "/api/applications", "GET", null, token, false);
			assertEquals(200, apps.statusCode(), apps.body());
			assertTrue(apps.body().contains("Example API"));
			var limited = send(port, "/api/playground/request?endpoint=%2Fweather", "POST", null, key, true);
			assertEquals(429, limited.statusCode(), limited.body());
			var ban = send(port, "/api/applications/" + appId + "/ip-ban?ip=192.0.2.1", "GET", null, token, false);
			assertEquals(200, ban.statusCode(), ban.body());
			assertTrue(ban.body().contains("\"blocked\":true"));
			var analytics = send(port, "/api/analytics/recent", "GET", null, token, false);
			assertEquals(200, analytics.statusCode(), analytics.body());
			assertTrue(analytics.body().contains("ALLOWED"));
		}
	}
}
