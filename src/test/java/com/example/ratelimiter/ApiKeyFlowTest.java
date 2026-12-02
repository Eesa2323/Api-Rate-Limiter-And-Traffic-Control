package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.example.ratelimiter.repository.ApiKeyRepository;
import com.example.ratelimiter.repository.ApplicationRepository;
import com.example.ratelimiter.repository.RequestTelemetryRepository;
import com.example.ratelimiter.entity.ApiKey;
import com.example.ratelimiter.entity.RequestTelemetry;
import com.example.ratelimiter.util.ApiKeyGenerator;
import com.example.ratelimiter.service.ratelimit.IpBanService;
import com.example.ratelimiter.service.ratelimit.UpstreamForwarder;
import com.example.ratelimiter.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import java.nio.charset.StandardCharsets;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiKeyFlowTest extends TestSecurityProperties {
	@LocalServerPort
	private int port;
	@Autowired
	private ApiKeyRepository keys;
	@Autowired
	private ApplicationRepository applications;
	@Autowired
	private RequestTelemetryRepository telemetry;
	@Autowired
	private JwtTokenProvider tokens;
	@MockitoBean
	private IpBanService bans;
	@MockitoBean
	private UpstreamForwarder forwarder;
	private final HttpClient client = HttpClient.newHttpClient();

	private HttpResponse<String> send(String path, String method, String body, String token, String apiKey) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
		if (token != null) request.header("Authorization", "Bearer " + token);
		if (apiKey != null) request.header("X-API-Key", apiKey);
		request.header("Content-Type", "application/json");
		request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
		return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private String field(String json, String name) {
		Matcher matcher = Pattern.compile("\"" + name + "\"\\s*:\\s*(?:\"([^\"]+)\"|(\\d+))").matcher(json);
		assertTrue(matcher.find(), () -> "Missing " + name + " in " + json);
		return matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
	}

	@Test
	void proxyRoutesUsingAuthenticatedKeysApplicationAndRejectsRevokedKeys() throws Exception {
		String token = field(send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null).body(), "token");
		String id = field(send("/api/applications", "POST",
			"{\"name\":\"Proxy app\",\"baseTargetUrl\":\"https://api.example.com/base\"}", token, null).body(), "id");
		String keysPath = "/api/applications/" + id + "/keys";
		String created = send(keysPath, "POST", "{\"name\":\"Key\"}", token, null).body();
		String key = field(created, "rawKey");
		when(forwarder.forward(eq("https://api.example.com/base"), eq("/items"), eq("x=1"), eq("POST"),
			eq("application/json"), nullable(String.class), any(byte[].class), any(HttpHeaders.class)))
			.thenReturn(ResponseEntity.status(201).body("upstream".getBytes(StandardCharsets.UTF_8)));
		String path = "/api/gateway/proxy/items?x=1";
		assertEquals(401, send(path, "POST", "{}", null, null).statusCode());
		HttpResponse<String> forwarded = send(path, "POST", "{}", null, key);
		assertEquals(201, forwarded.statusCode(), forwarded.body());
		assertEquals("upstream", forwarded.body());
		verify(forwarder).forward(eq("https://api.example.com/base"), eq("/items"), eq("x=1"), eq("POST"),
			eq("application/json"), nullable(String.class), eq("{}".getBytes(StandardCharsets.UTF_8)), any(HttpHeaders.class));
		assertEquals(204, send(keysPath + "/" + field(created, "id"), "DELETE", null, token, null).statusCode());
		assertEquals(403, send(path, "POST", "{}", null, key).statusCode());
		verifyNoMoreInteractions(forwarder);
	}

	@Test
	void playgroundFailsClosedWhenStorageIsUnavailable() throws Exception {
		HttpResponse<String> register = send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null);
		assertEquals(200, register.statusCode(), register.body());
		String token = field(register.body(), "token");
		HttpResponse<String> app = send("/api/applications", "POST", "{\"name\":\"Unavailable storage\"}", token, null);
		assertEquals(200, app.statusCode(), app.body());
		String appId = field(app.body(), "id");
		HttpResponse<String> policy = send("/api/applications/" + appId + "/policies", "POST",
			"{\"name\":\"Limit\",\"algorithm\":\"SLIDING_WINDOW\",\"requestsLimit\":5,\"windowSizeSeconds\":60}", token, null);
		assertEquals(200, policy.statusCode(), policy.body());
		HttpResponse<String> created = send("/api/applications/" + appId + "/keys", "POST", "{\"name\":\"Key\"}", token, null);
		assertEquals(200, created.statusCode(), created.body());
		when(bans.remainingMillis(anyLong(), anyString())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("storage unavailable"));
		HttpResponse<String> response = send("/api/playground/request?endpoint=%2Fweather", "POST",
			null, null, field(created.body(), "rawKey"));
		assertEquals(503, response.statusCode(), response.body());
		assertTrue(response.body().contains("Rate-limit service unavailable"));
	}

	@Test
	void tokenForReusedUserIdCannotAccessDifferentAccount() throws Exception {
		var register = send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null);
		assertEquals(200, register.statusCode(), register.body());
		String token = field(register.body(), "token");
		String staleToken = tokens.generateToken("old-user@example.com", tokens.getUserIdFromToken(token));
		assertEquals(401, send("/api/applications", "GET", null, staleToken, null).statusCode());
		assertEquals(200, send("/api/applications", "GET", null, token, null).statusCode());
	}

	@Test
	void playgroundEnforcesConfiguredSlidingWindow() throws Exception {
		HttpResponse<String> register = send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null);
		assertEquals(200, register.statusCode(), register.body());
		String token = field(register.body(), "token");
		HttpResponse<String> app = send("/api/applications", "POST", "{\"name\":\"Rate test\"}", token, null);
		assertEquals(200, app.statusCode(), app.body());
		String appId = field(app.body(), "id");
		HttpResponse<String> policy = send("/api/applications/" + appId + "/policies", "POST",
			"{\"name\":\"Five per minute\",\"algorithm\":\"SLIDING_WINDOW\",\"requestsLimit\":5,\"windowSizeSeconds\":60}", token, null);
		assertEquals(200, policy.statusCode(), policy.body());
		HttpResponse<String> created = send("/api/applications/" + appId + "/keys", "POST", "{\"name\":\"Key\"}", token, null);
		assertEquals(200, created.statusCode(), created.body());
		String key = field(created.body(), "rawKey");
		String path = "/api/playground/request?endpoint=%2Fweather";
		assertEquals(401, send("/api/gateway/demo/weather", "GET", null, null, null).statusCode());
		for (int i = 0; i < 5; i++) {
			HttpResponse<String> response = i == 0
				? send("/api/gateway/demo/weather", "POST", "{\"sample\":true}", null, key)
				: send(path, "POST", null, null, key);
			assertEquals(200, response.statusCode(), response.body());
			if (i == 0) {
				assertTrue(response.body().contains("\"endpoint\":\"/weather\""));
				assertTrue(response.body().contains("sample"));
			}
			assertEquals("5", response.headers().firstValue("X-RateLimit-Limit").orElse(""));
			assertEquals(Integer.toString(4 - i), response.headers().firstValue("X-RateLimit-Remaining").orElse(""));
			assertTrue(response.headers().firstValue("X-RateLimit-Reset").isPresent());
		}
		HttpResponse<String> blocked = send("/api/gateway/demo/weather", "GET", null, null, key);
		assertEquals(429, blocked.statusCode(), blocked.body());
		assertEquals("0", blocked.headers().firstValue("X-RateLimit-Remaining").orElse(""));
		assertTrue(Long.parseLong(blocked.headers().firstValue("Retry-After").orElse("0")) > 0);
		HttpResponse<String> recent = send("/api/analytics/recent", "GET", null, token, null);
		assertEquals(200, recent.statusCode(), recent.body());
		assertTrue(recent.body().contains("RATE_LIMITED"));
	}

	@Test
	void policyResponsesAreSafeAndInputsAreValidated() throws Exception {
		HttpResponse<String> register = send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null);
		assertEquals(200, register.statusCode(), register.body());
		String token = field(register.body(), "token");
		HttpResponse<String> app = send("/api/applications", "POST", "{\"name\":\"Policy test\"}", token, null);
		assertEquals(200, app.statusCode(), app.body());
		assertFalse(app.body().contains("passwordHash"));
		HttpResponse<String> applicationsList = send("/api/applications", "GET", null, token, null);
		assertEquals(200, applicationsList.statusCode(), applicationsList.body());
		assertFalse(applicationsList.body().contains("passwordHash"));
		String policies = "/api/applications/" + field(app.body(), "id") + "/policies";
		String body = "{\"name\":\"Limit\",\"description\":\"First\",\"algorithm\":\"SLIDING_WINDOW\",\"requestsLimit\":5,\"windowSizeSeconds\":60,\"scopeType\":\"IP_ADDRESS\",\"endpointPattern\":\"/v1/**\"}";
		HttpResponse<String> created = send(policies, "POST", body, token, null);
		assertEquals(200, created.statusCode(), created.body());
		assertTrue(created.body().contains("\"requestsLimit\":5"));
		assertTrue(created.body().contains("\"scopeType\":\"IP_ADDRESS\""));
		assertTrue(created.body().contains("\"endpointPattern\":\"/v1/**\""));
		assertFalse(created.body().contains("passwordHash"));
		assertFalse(created.body().contains("application\":"));
		String policy = policies + "/" + field(created.body(), "id");
		HttpResponse<String> updated = send(policy, "PUT", "{\"description\":\"Changed\",\"requestsLimit\":7,\"scopeType\":\"GLOBAL\",\"endpointPattern\":\"\"}", token, null);
		assertEquals(200, updated.statusCode(), updated.body());
		assertTrue(updated.body().contains("\"description\":\"Changed\""));
		assertTrue(updated.body().contains("\"requestsLimit\":7"));
		assertTrue(updated.body().contains("\"scopeType\":\"GLOBAL\""));
		assertTrue(updated.body().contains("\"endpointPattern\":null"));
		HttpResponse<String> listed = send(policies, "GET", null, token, null);
		assertEquals(200, listed.statusCode(), listed.body());
		assertTrue(listed.body().contains("\"description\":\"Changed\""));
		assertFalse(listed.body().contains("passwordHash"));
		assertEquals(400, send(policies, "POST", body.replace("\"requestsLimit\":5", "\"requestsLimit\":0"), token, null).statusCode());
		assertEquals(400, send(policies, "POST", body.replace("\"requestsLimit\":5", "\"requestsLimit\":1.5"), token, null).statusCode());
		assertEquals(400, send(policy, "PUT", "{\"algorithm\":\"INVALID\"}", token, null).statusCode());
		assertEquals(400, send(policy, "PUT", "{\"windowSizeSeconds\":null}", token, null).statusCode());
		assertEquals(400, send(policy, "PUT", "{\"scopeType\":\"UNKNOWN\"}", token, null).statusCode());
		assertEquals(400, send(policy, "PUT", "{\"endpointPattern\":\"/v1/.*\"}", token, null).statusCode());
		assertEquals(400, send(policy, "PUT", "{\"enableThrottling\":true}", token, null).statusCode());
		assertEquals(400, send(policy, "PUT", "{\"throttleDelayMs\":2001}", token, null).statusCode());
		HttpResponse<String> throttled = send(policy, "PUT", "{\"enableThrottling\":true,\"throttleDelayMs\":500}", token, null);
		assertEquals(200, throttled.statusCode(), throttled.body());
		assertTrue(throttled.body().contains("\"enableThrottling\":true"));
		assertTrue(throttled.body().contains("\"throttleDelayMs\":500"));
		HttpResponse<String> blockedPolicy = send(policy, "PUT", "{\"enableIpBlocking\":true,\"blockDurationSeconds\":120}", token, null);
		assertEquals(200, blockedPolicy.statusCode(), blockedPolicy.body());
		assertTrue(blockedPolicy.body().contains("\"enableIpBlocking\":true"));
		assertTrue(blockedPolicy.body().contains("\"blockDurationSeconds\":120"));
		assertEquals(400, send(policy, "PUT", "{\"blockDurationSeconds\":86401}", token, null).statusCode());
		String banPath = "/api/applications/" + field(app.body(), "id") + "/ip-ban";
		assertEquals(400, send(banPath, "POST", "{\"ip\":\"127.0.0.1\",\"durationSeconds\":1.5}", token, null).statusCode());
		String otherToken = field(send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null).body(), "token");
		assertEquals(404, send(banPath + "?ip=127.0.0.1", "DELETE", null, otherToken, null).statusCode());
		verify(bans, never()).unban(anyLong(), anyString());
		assertEquals(204, send(policy, "DELETE", null, token, null).statusCode());
		assertEquals("[]", send(policies, "GET", null, token, null).body());
	}

	@Test
	void generatedKeyWorksAndRevocationTakesEffect() throws Exception {
		HttpResponse<String> register = send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null);
		assertEquals(200, register.statusCode(), register.body());
		String token = field(register.body(), "token");
		HttpResponse<String> app = send("/api/applications", "POST", "{\"name\":\"Test API\"}", token, null);
		assertEquals(200, app.statusCode(), app.body());
		String appId = field(app.body(), "id");
		String keysPath = "/api/applications/" + appId + "/keys";
		HttpResponse<String> created = send(keysPath, "POST", "{\"name\":\"Test key\"}", token, null);
		assertEquals(200, created.statusCode(), created.body());
		String key = field(created.body(), "rawKey");
		String keyId = field(created.body(), "id");
		assertTrue(created.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
		String hash = keys.findById(Long.parseLong(keyId)).orElseThrow().getKeyHash();
		assertTrue(hash.startsWith("$2"));
		assertFalse(hash.contains(key.substring(key.indexOf('.') + 1)));
		HttpResponse<String> list = send(keysPath, "GET", null, token, null);
		assertEquals(200, list.statusCode(), list.body());
		assertFalse(list.body().contains(key));
		assertFalse(list.body().contains("keyHash"));
		String playground = "/api/playground/request?endpoint=%2Fweather";
		HttpResponse<String> playgroundResponse = send(playground, "POST", null, null, key);
		assertEquals(200, playgroundResponse.statusCode());
		assertFalse(playgroundResponse.body().contains("X-RateLimit-Remaining"));
		assertTrue(playgroundResponse.headers().firstValue("X-RateLimit-Remaining").isEmpty());
		assertNotNull(keys.findById(Long.parseLong(keyId)).orElseThrow().getLastUsedAt());
		RequestTelemetry event = new RequestTelemetry();
		event.setApiKey(keys.findById(Long.parseLong(keyId)).orElseThrow());
		event.setClientIp("192.0.2.1");
		event.setEndpoint("/private-test");
		event.setStatus(RequestTelemetry.RequestStatus.ALLOWED);
		telemetry.save(event);
		HttpResponse<String> second = send("/api/auth/register", "POST",
			"{\"email\":\"" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}", null, null);
		assertEquals(200, second.statusCode(), second.body());
		String otherToken = field(second.body(), "token");
		for (String path : new String[]{"/api/analytics/recent", "/api/analytics/ip/192.0.2.1"}) {
			HttpResponse<String> own = send(path, "GET", null, token, null);
			HttpResponse<String> other = send(path, "GET", null, otherToken, null);
			assertEquals(200, own.statusCode(), own.body());
			assertTrue(own.body().contains("/private-test"));
			assertFalse(own.body().contains("keyHash"));
			assertEquals(200, other.statusCode(), other.body());
			assertFalse(other.body().contains("/private-test"));
		}
		String alteredKey = key.substring(0, key.length() - 1) + (key.endsWith("a") ? "b" : "a");
		assertEquals(403, send(playground, "POST", null, null, alteredKey).statusCode());
		assertEquals(403, send(playground, "POST", null, null, key + "x").statusCode());
		assertEquals(204, send(keysPath + "/" + keyId, "DELETE", null, token, null).statusCode());
		assertEquals(403, send(playground, "POST", null, null, key).statusCode());

		String oldSecret = ApiKeyGenerator.generateRandomKey();
		ApiKey legacy = new ApiKey();
		legacy.setApplication(applications.findById(Long.parseLong(appId)).orElseThrow());
		legacy.setName("Legacy key");
		legacy.setKeyHash(ApiKeyGenerator.hashKey(oldSecret));
		keys.save(legacy);
		assertEquals(200, send(playground, "POST", null, null, oldSecret).statusCode());
		assertEquals(204, send("/api/applications/" + appId, "DELETE", null, token, null).statusCode());
		assertEquals(403, send(playground, "POST", null, null, oldSecret).statusCode());
	}
}
