package com.example.ratelimiter.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "request_telemetry", indexes = {
	@Index(name = "idx_api_key_id", columnList = "api_key_id"),
	@Index(name = "idx_status", columnList = "status"),
	@Index(name = "idx_created_at", columnList = "created_at")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RequestTelemetry {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "api_key_id")
	private ApiKey apiKey;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "policy_id")
	private RateLimitPolicy policy;

	@Column(name = "client_ip")
	private String clientIp;

	@Column(name = "endpoint")
	private String endpoint;

	@Column(name = "http_method")
	private String httpMethod;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RequestStatus status;

	@Column(name = "response_time_ms")
	private Long responseTimeMs;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt = LocalDateTime.now();

	public enum RequestStatus {
		ALLOWED,
		RATE_LIMITED,
		THROTTLED,
		IP_BLOCKED
	}
}
