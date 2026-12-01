package com.example.ratelimiter.service.ratelimit;

import com.example.ratelimiter.entity.ApiKey;
import com.example.ratelimiter.service.ApiKeyService;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

@Service
public class RequestCheckService {
	private static final Logger log = LoggerFactory.getLogger(RequestCheckService.class);
	private final ApiKeyService apiKeyService;
	private final RateLimitEnforcementService enforcementService;

	public RequestCheckService(ApiKeyService apiKeyService, RateLimitEnforcementService enforcementService) {
		this.apiKeyService = apiKeyService;
		this.enforcementService = enforcementService;
	}

	public ResponseEntity<Map<String, Object>> check(String rawKey, String method, String endpoint, String clientIp) {
		return checkWithApplication(rawKey, method, endpoint, clientIp).response();
	}

	public record CheckedRequest(ResponseEntity<Map<String, Object>> response, String targetUrl) {}

	public CheckedRequest checkWithApplication(String rawKey, String method, String endpoint, String clientIp) {
		if (rawKey == null || rawKey.isEmpty()) {
			return new CheckedRequest(ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Missing X-API-Key header")), null);
		}
		Optional<ApiKey> apiKey = apiKeyService.authenticate(rawKey);
		if (apiKey.isEmpty()) {
			return new CheckedRequest(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Invalid API key")), null);
		}
		RateLimitEnforcementService.RateLimitDecision decision;
		try {
			decision = enforcementService.checkRateLimit(apiKey.get(), endpoint, clientIp, method);
		} catch (DataAccessException ex) {
			log.error("Rate-limit check failed", ex);
			return new CheckedRequest(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(Map.of("error", "Rate-limit service unavailable")), null);
		}
		HttpHeaders headers = new HttpHeaders();
		if (decision.limit > 0) {
			// The store uses milliseconds; HTTP quota and retry headers use seconds.
			headers.set("X-RateLimit-Limit", Long.toString(decision.limit));
			headers.set("X-RateLimit-Remaining", Long.toString(decision.remaining));
			headers.set("X-RateLimit-Reset", Long.toString((decision.resetMillis + 999) / 1000));
		}
		if (!decision.allowed) {
			headers.set("Retry-After", Long.toString(Math.max(1, (decision.retryMillis + 999) / 1000)));
			return new CheckedRequest(ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).headers(headers)
				.body(Map.of("error", decision.ipBlocked ? "IP address temporarily blocked" : "Rate limit exceeded")), null);
		}
		return new CheckedRequest(ResponseEntity.ok().headers(headers).body(Map.of(
			"status", "allowed", "method", method, "endpoint", endpoint,
			"message", "Request processed successfully")), apiKey.get().getApplication().getBaseTargetUrl());
	}
}
