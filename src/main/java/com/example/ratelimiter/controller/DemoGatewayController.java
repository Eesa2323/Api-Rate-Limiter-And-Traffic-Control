package com.example.ratelimiter.controller;

import com.example.ratelimiter.service.ratelimit.RequestCheckService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoGatewayController {
	private final RequestCheckService requestChecks;

	public DemoGatewayController(RequestCheckService requestChecks) {
		this.requestChecks = requestChecks;
	}

	@RequestMapping(value = "/api/gateway/demo/**", method = {
		RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE
	})
	public ResponseEntity<Map<String, Object>> echo(
			@RequestHeader(value = "X-API-Key", required = false) String apiKey,
			@RequestBody(required = false) String body, HttpServletRequest request) {
		String prefix = request.getContextPath() + "/api/gateway/demo";
		String endpoint = request.getRequestURI().substring(prefix.length());
		if (endpoint.isEmpty()) endpoint = "/";
		// This echo uses the same policy checks as the forwarding gateway.
		ResponseEntity<Map<String, Object>> decision = requestChecks.check(
			apiKey, request.getMethod(), endpoint, request.getRemoteAddr());
		if (!decision.getStatusCode().is2xxSuccessful()) return decision;
		return ResponseEntity.ok().headers(decision.getHeaders()).body(Map.of(
			"status", "ok", "method", request.getMethod(), "endpoint", endpoint,
			"body", body == null ? "" : body));
	}
}
