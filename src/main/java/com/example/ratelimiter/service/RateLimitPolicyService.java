package com.example.ratelimiter.service;

import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.entity.RateLimitPolicy;
import com.example.ratelimiter.repository.RateLimitPolicyRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class RateLimitPolicyService {

	private final RateLimitPolicyRepository policyRepository;

	public RateLimitPolicyService(RateLimitPolicyRepository policyRepository) {
		this.policyRepository = policyRepository;
	}

	public RateLimitPolicy createPolicy(Application application, String name, String description,
			RateLimitPolicy.RateLimitAlgorithm algorithm, Integer requestsLimit, Integer windowSizeSeconds,
			RateLimitPolicy.PolicyScopeType scope, String pattern, Boolean throttling, Integer delayMs,
			Boolean ipBlocking, Integer blockDuration) {
		RateLimitPolicy policy = new RateLimitPolicy();
		policy.setApplication(application);
		policy.setName(name);
		policy.setDescription(description);
		policy.setAlgorithm(algorithm);
		policy.setRequestsLimit(requestsLimit);
		policy.setWindowSizeSeconds(windowSizeSeconds);
		if (scope != null) policy.setScopeType(scope);
		if (pattern != null && !pattern.isEmpty()) policy.setEndpointPattern(pattern);
		setThrottling(policy, throttling, delayMs);
		setIpBlocking(policy, ipBlocking, blockDuration);
		policy.setActive(true);
		policy.setCreatedAt(LocalDateTime.now());

		return policyRepository.save(policy);
	}

	public List<RateLimitPolicy> getApplicationPolicies(Application application) {
		return policyRepository.findByApplicationAndActive(application, true);
	}

	public RateLimitPolicy getPolicy(Long policyId, Application application) {
		return policyRepository.findByIdAndApplication(policyId, application)
			.orElseThrow(() -> new IllegalArgumentException("Policy not found"));
	}

	public RateLimitPolicy updatePolicy(Long policyId, Application application, String name,
			String description, RateLimitPolicy.RateLimitAlgorithm algorithm, Integer requestsLimit, Integer windowSizeSeconds,
			RateLimitPolicy.PolicyScopeType scope, String pattern, Boolean throttling, Integer delayMs,
			Boolean ipBlocking, Integer blockDuration) {
		RateLimitPolicy policy = getPolicy(policyId, application);
		if (name != null) policy.setName(name);
		if (description != null) policy.setDescription(description);
		if (algorithm != null) policy.setAlgorithm(algorithm);
		if (requestsLimit != null) policy.setRequestsLimit(requestsLimit);
		if (windowSizeSeconds != null) policy.setWindowSizeSeconds(windowSizeSeconds);
		if (scope != null) policy.setScopeType(scope);
		// An empty pattern clears the filter; an omitted pattern leaves it unchanged.
		if (pattern != null) policy.setEndpointPattern(pattern.isEmpty() ? null : pattern);
		setThrottling(policy, throttling, delayMs);
		setIpBlocking(policy, ipBlocking, blockDuration);
		policy.setUpdatedAt(LocalDateTime.now());

		return policyRepository.save(policy);
	}

	private void setThrottling(RateLimitPolicy policy, Boolean enabled, Integer delayMs) {
		if (enabled != null) policy.setEnableThrottling(enabled);
		if (delayMs != null) policy.setThrottleDelayMs(delayMs);
		// Validate the resulting settings, including values retained from an earlier update.
		if (Boolean.TRUE.equals(policy.getEnableThrottling()) &&
				(policy.getThrottleDelayMs() == null || policy.getThrottleDelayMs() < 1 ||
				 policy.getThrottleDelayMs() > 2000)) {
			throw new org.springframework.web.server.ResponseStatusException(
				org.springframework.http.HttpStatus.BAD_REQUEST, "Enabled throttling requires a delay from 1 to 2000 ms");
		}
	}

	private void setIpBlocking(RateLimitPolicy policy, Boolean enabled, Integer duration) {
		if (enabled != null) policy.setEnableIpBlocking(enabled);
		if (duration != null) policy.setBlockDurationSeconds(duration);
		if (Boolean.TRUE.equals(policy.getEnableIpBlocking()) &&
				(policy.getBlockDurationSeconds() == null || policy.getBlockDurationSeconds() < 1 ||
				 policy.getBlockDurationSeconds() > 86400)) {
			throw new org.springframework.web.server.ResponseStatusException(
				org.springframework.http.HttpStatus.BAD_REQUEST, "IP ban duration must be from 1 to 86400 seconds");
		}
	}

	public void deletePolicy(Long policyId, Application application) {
		RateLimitPolicy policy = getPolicy(policyId, application);
		policy.setActive(false);
		policy.setUpdatedAt(LocalDateTime.now());
		policyRepository.save(policy);
	}
}
