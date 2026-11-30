package com.example.ratelimiter.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.example.ratelimiter.entity.RateLimitPolicy;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitPolicyDto {
	private Long id;
	private Long applicationId;
	private String name;
	private String description;
	private RateLimitPolicy.RateLimitAlgorithm algorithm;
	private Integer requestsLimit;
	private Integer windowSizeSeconds;
	private RateLimitPolicy.PolicyScopeType scopeType;
	private String endpointPattern;
	private Boolean enableThrottling;
	private Integer throttleDelayMs;
	private Boolean enableIpBlocking;
	private Integer blockDurationSeconds;
	private Boolean active;

	public static RateLimitPolicyDto from(RateLimitPolicy policy) {
		return new RateLimitPolicyDto(policy.getId(), policy.getApplication().getId(),
			policy.getName(), policy.getDescription(), policy.getAlgorithm(),
			policy.getRequestsLimit(), policy.getWindowSizeSeconds(), policy.getScopeType(),
			policy.getEndpointPattern(), policy.getEnableThrottling(), policy.getThrottleDelayMs(),
			policy.getEnableIpBlocking(), policy.getBlockDurationSeconds(), policy.getActive());
	}
}
