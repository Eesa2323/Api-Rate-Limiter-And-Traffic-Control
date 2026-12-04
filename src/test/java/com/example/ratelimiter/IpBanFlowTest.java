package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.annotation.Autowired;
import com.example.ratelimiter.repository.UserRepository;
import com.example.ratelimiter.security.JwtTokenProvider;
import com.example.ratelimiter.service.GuestCleanupService;
import com.example.ratelimiter.service.AuthService;
import com.example.ratelimiter.dto.AuthRequest;
import java.time.LocalDateTime;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IpBanFlowTest extends TestSecurityProperties {
	@LocalServerPort private int port;
	private final HttpClient client = HttpClient.newHttpClient();
	@Autowired private UserRepository users;
	@Autowired private JwtTokenProvider tokens;
	@Autowired private GuestCleanupService cleanup;
	@Autowired private AuthService auth;

	private HttpResponse<String> send(String path, String method, String body, String token, String key) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
		if (token != null) request.header("Authorization", "Bearer " + token);
		if (key != null) request.header("X-API-Key", key);
		request.header("Content-Type", "application/json");
		return client.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
			: HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private String field(String json, String name) {
		Matcher match = Pattern.compile("\"" + name + "\"\\s*:\\s*(?:\"([^\"]+)\"|(\\d+))").matcher(json);
		assertTrue(match.find(), json);
		return match.group(1) != null ? match.group(1) : match.group(2);
	}

	@Test
	void guestWorkspaceIsIsolatedPreconfiguredAndExpires() throws Exception {
		HttpResponse<String> guest = send("/api/auth/guest?setup=true", "POST", null, null, null);
		assertEquals(200, guest.statusCode(), guest.body());
		assertTrue(guest.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
		String token = field(guest.body(), "token");
		assertTrue(new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8)
			.contains("\"guest\":true"));
		assertTrue(guest.body().contains("\"created\":true"));
		String appId = field(guest.body(), "applicationId");
		String key = field(guest.body(), "rawKey");
		assertTrue(send("/api/demo/setup", "POST", null, token, null).body().contains("\"created\":false"));
		assertTrue(send("/api/applications", "GET", null, token, null).body().contains("Example API"));
		assertTrue(send("/api/applications/" + appId + "/policies", "GET", null, token, null).body().contains("\"enableIpBlocking\":true"));
		for (int i = 0; i < 8; i++) {
			HttpResponse<String> response = send("/api/playground/request?endpoint=%2Fweather", "POST", null, null, key);
			assertEquals(i < 5 ? 200 : 429, response.statusCode(), response.body());
		}
		assertTrue(send("/api/analytics/recent", "GET", null, token, null).body().contains("IP_BLOCKED"));
		String other = field(send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null).body(), "token");
		var otherSetup = send("/api/demo/setup", "POST", null, other, null);
		assertEquals(200, otherSetup.statusCode(), otherSetup.body());
		assertNotEquals(appId, field(otherSetup.body(), "applicationId"));
		assertFalse(send("/api/applications", "GET", null, other, null).body().contains("\"id\":" + appId + ","));
		assertFalse(send("/api/analytics/recent", "GET", null, other, null).body().contains("IP_BLOCKED"));
		var user = users.findById(tokens.getUserIdFromToken(token)).orElseThrow();
		assertThrows(IllegalStateException.class, () -> auth.login(new AuthRequest(user.getEmail(), "password123")));
		user.setGuestExpiresAt(LocalDateTime.now().minusMinutes(1));
		users.saveAndFlush(user);
		assertFalse(send("/api/applications", "GET", null, token, null).statusCode() == 200);
		assertEquals(403, send("/api/playground/request?endpoint=%2Fweather", "POST", null, null, key).statusCode());
		cleanup.cleanExpiredGuests();
		assertTrue(users.findById(user.getId()).isEmpty());
		assertEquals(200, send("/api/applications", "GET", null, other, null).statusCode());
	}

	@Test
	void automaticAndManualBansEnforceAndUnblock() throws Exception {
		String token = field(send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null).body(), "token");
		String id = field(send("/api/applications", "POST", "{\"name\":\"Ban flow\"}", token, null).body(), "id");
		String app = "/api/applications/" + id;
		String key = field(send(app + "/keys", "POST", "{\"name\":\"Key\"}", token, null).body(), "rawKey");
		String bans = app + "/ip-ban";
		String playground = "/api/playground/request?endpoint=%2Fweather";

		assertEquals(200, send(bans, "POST", "{\"ip\":\"127.0.0.1\",\"durationSeconds\":30}", token, null).statusCode());
		HttpResponse<String> blocked = send(playground, "POST", null, null, key);
		assertEquals(429, blocked.statusCode(), blocked.body());
		assertTrue(blocked.body().contains("temporarily blocked"));
		assertTrue(blocked.headers().firstValue("Retry-After").isPresent());
		assertEquals(204, send(bans + "?ip=127.0.0.1", "DELETE", null, token, null).statusCode());
		assertEquals(200, send(playground, "POST", null, null, key).statusCode());

		assertEquals(200, send(app + "/policies", "POST",
			"{\"name\":\"Block\",\"algorithm\":\"SLIDING_WINDOW\",\"requestsLimit\":1,\"windowSizeSeconds\":60,\"enableIpBlocking\":true,\"blockDurationSeconds\":30}", token, null).statusCode());
		assertEquals(200, send(playground, "POST", null, null, key).statusCode());
		for (int i = 0; i < 2; i++) {
			HttpResponse<String> limited = send(playground, "POST", null, null, key);
			assertEquals(429, limited.statusCode());
			assertTrue(limited.body().contains("Rate limit exceeded"));
		}
		blocked = send(playground, "POST", null, null, key);
		assertEquals(429, blocked.statusCode());
		assertTrue(blocked.body().contains("temporarily blocked"));
		assertTrue(send(bans + "?ip=127.0.0.1", "GET", null, token, null).body().contains("\"blocked\":true"));
		assertTrue(send("/api/analytics/recent", "GET", null, token, null).body().contains("IP_BLOCKED"));
		assertEquals(204, send(bans + "?ip=127.0.0.1", "DELETE", null, token, null).statusCode());
	}
}
