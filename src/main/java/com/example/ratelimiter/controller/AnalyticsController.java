package com.example.ratelimiter.controller;

import com.example.ratelimiter.entity.RequestTelemetry;
import com.example.ratelimiter.repository.RequestTelemetryRepository;
import com.example.ratelimiter.security.UserPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
	public record TelemetryResponse(Long id, String endpoint, String httpMethod,
			RequestTelemetry.RequestStatus status, String clientIp,
			LocalDateTime createdAt, Long responseTimeMs) {
		static TelemetryResponse from(RequestTelemetry event) {
			return new TelemetryResponse(event.getId(), event.getEndpoint(), event.getHttpMethod(),
				event.getStatus(), event.getClientIp(), event.getCreatedAt(), event.getResponseTimeMs());
		}
	}

	private final RequestTelemetryRepository telemetryRepository;

	public AnalyticsController(RequestTelemetryRepository telemetryRepository) {
		this.telemetryRepository = telemetryRepository;
	}

	@GetMapping("/recent")
	public ResponseEntity<List<TelemetryResponse>> getRecentRequests(
			@AuthenticationPrincipal UserPrincipal principal,
			@RequestParam(defaultValue = "3600") long sinceSeconds) {
		LocalDateTime since = LocalDateTime.now().minusSeconds(sinceSeconds);
		// Scope telemetry to the authenticated owner, not just the requested time range.
		return ResponseEntity.ok(telemetryRepository.findRecentRequests(principal.getId(), since).stream()
			.map(TelemetryResponse::from).toList());
	}

	@GetMapping("/ip/{ip}")
	public ResponseEntity<List<TelemetryResponse>> getRequestsByIp(
			@AuthenticationPrincipal UserPrincipal principal,
			@PathVariable String ip,
			@RequestParam(defaultValue = "3600") long sinceSeconds) {
		LocalDateTime since = LocalDateTime.now().minusSeconds(sinceSeconds);
		return ResponseEntity.ok(telemetryRepository.findRequestsByIp(principal.getId(), ip, since).stream()
			.map(TelemetryResponse::from).toList());
	}
}
