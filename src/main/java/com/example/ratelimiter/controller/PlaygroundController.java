package com.example.ratelimiter.controller;

import com.example.ratelimiter.service.ratelimit.RequestCheckService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/playground")
public class PlaygroundController {
	private final RequestCheckService requestChecks;

	public PlaygroundController(RequestCheckService requestChecks) {
		this.requestChecks = requestChecks;
	}

	@PostMapping("/request")
	public ResponseEntity<Map<String, Object>> testRequest(
			@RequestHeader(value = "X-API-Key", required = false) String apiKeyHeader,
			@RequestParam(defaultValue = "GET") String method,
			@RequestParam String endpoint,
			@RequestBody(required = false) String payload,
			HttpServletRequest request) {
		
		// Simulate the policy check only; the payload is not forwarded to an upstream.
		return requestChecks.check(apiKeyHeader, method, endpoint, request.getRemoteAddr());
	}
}
