package com.example.ratelimiter.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "rate_limit_policies")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitPolicy {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "application_id", nullable = false)
	private Application application;

	@Column(nullable = false)
	private String name;

	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RateLimitAlgorithm algorithm = RateLimitAlgorithm.TOKEN_BUCKET;

	@Column(name = "requests_limit", nullable = false)
	private Integer requestsLimit;

	@Column(name = "window_size_seconds", nullable = false)
	private Integer windowSizeSeconds = 60;

	@Column(name = "scope_type")
	@Enumerated(EnumType.STRING)
	private PolicyScopeType scopeType = PolicyScopeType.API_KEY;

	@Column(name = "endpoint_pattern")
	private String endpointPattern;

	@Column(name = "enable_throttling")
	private Boolean enableThrottling = false;

	@Column(name = "throttle_delay_ms")
	private Integer throttleDelayMs = 0;

	@Column(name = "enable_ip_blocking")
	private Boolean enableIpBlocking = false;

	@Column(name = "block_duration_seconds")
	private Integer blockDurationSeconds = 300;

	private Boolean active = true;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt = LocalDateTime.now();

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@PreUpdate
	public void preUpdate() {
		this.updatedAt = LocalDateTime.now();
	}

	public enum RateLimitAlgorithm {
		TOKEN_BUCKET,
		LEAKY_BUCKET,
		SLIDING_WINDOW
	}

	public enum PolicyScopeType {
		API_KEY,
		ENDPOINT,
		IP_ADDRESS,
		GLOBAL
	}
}
