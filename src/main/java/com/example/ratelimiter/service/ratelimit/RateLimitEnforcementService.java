package com.example.ratelimiter.service.ratelimit;

import com.example.ratelimiter.entity.ApiKey;
import com.example.ratelimiter.entity.RateLimitPolicy;
import com.example.ratelimiter.entity.RequestTelemetry;
import com.example.ratelimiter.repository.RateLimitPolicyRepository;
import com.example.ratelimiter.repository.RequestTelemetryRepository;
import org.springframework.stereotype.Service;
import java.util.Comparator;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@Service
public class RateLimitEnforcementService {

	private final RateLimitPolicyRepository policyRepository;
	private final RequestTelemetryRepository telemetryRepository;
	private final DatabaseRateLimitStore rateLimiter;
	private final IpBanService bans;
	private final Semaphore throttleSlots = new Semaphore(64);

	public RateLimitEnforcementService(
			RateLimitPolicyRepository policyRepository,
			RequestTelemetryRepository telemetryRepository,
			DatabaseRateLimitStore rateLimiter, IpBanService bans) {
		this.policyRepository = policyRepository;
		this.telemetryRepository = telemetryRepository;
		this.rateLimiter = rateLimiter;
		this.bans = bans;
	}

	public RateLimitDecision checkRateLimit(ApiKey apiKey, String endpoint, String clientIp, String method) {
		if (apiKey == null || apiKey.getApplication() == null) {
			throw new IllegalArgumentException("Invalid API key");
		}

		long appId = apiKey.getApplication().getId();
		long banMillis = bans.remainingMillis(appId, clientIp);
		if (banMillis > 0) {
			recordTelemetry(apiKey, null, clientIp, endpoint, method, RequestTelemetry.RequestStatus.IP_BLOCKED);
			return new RateLimitDecision(false, 0, 0, 0, banMillis, true);
		}
		var policies = policyRepository.findByApplicationAndActive(apiKey.getApplication(), true);
		
		// Check in a stable order; the first rejection stops further policy checks.
		policies.sort(Comparator.comparing(RateLimitPolicy::getId));
		RateLimitDecision mostRestrictive = null;
		long requestDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
		for (RateLimitPolicy policy : policies) {
			if (shouldApplyPolicy(policy, endpoint)) {
				String key = generateRateLimitKey(policy, apiKey, endpoint, clientIp);
				DatabaseRateLimitStore.Result result = rateLimiter.check(key, policy);
				boolean throttled = false;
				// Bound both concurrent waits and the total time spent waiting on this request.
				if (!result.allowed() && Boolean.TRUE.equals(policy.getEnableThrottling()) &&
						policy.getThrottleDelayMs() != null && policy.getThrottleDelayMs() > 0 &&
						throttleSlots.tryAcquire()) {
					try {
						long policyDeadline = Math.min(requestDeadline, System.nanoTime() +
							TimeUnit.MILLISECONDS.toNanos(Math.min(policy.getThrottleDelayMs(), 2000)));
						while (!result.allowed() && result.retryMillis() > 0) {
							long waitNanos = TimeUnit.MILLISECONDS.toNanos(result.retryMillis());
							if (waitNanos > policyDeadline - System.nanoTime()) break;
							try {
								TimeUnit.NANOSECONDS.sleep(waitNanos);
							} catch (InterruptedException ex) {
								Thread.currentThread().interrupt();
								break;
							}
							throttled = true;
							result = rateLimiter.check(key, policy);
						}
					} finally {
						throttleSlots.release();
					}
				}

				long newBan = 0;
				if (!result.allowed() && Boolean.TRUE.equals(policy.getEnableIpBlocking())) {
					newBan = bans.recordViolation(appId, policy.getId(), clientIp,
						policy.getWindowSizeSeconds(), policy.getBlockDurationSeconds());
				}
				recordTelemetry(apiKey, policy, clientIp, endpoint, method, newBan > 0
					? RequestTelemetry.RequestStatus.IP_BLOCKED : result.allowed()
					? (throttled ? RequestTelemetry.RequestStatus.THROTTLED : RequestTelemetry.RequestStatus.ALLOWED)
					: RequestTelemetry.RequestStatus.RATE_LIMITED);

				RateLimitDecision decision = new RateLimitDecision(result.allowed(), policy.getRequestsLimit(),
					result.remaining(), result.resetMillis(), newBan > 0 ? newBan : result.retryMillis(), newBan > 0);
				if (!result.allowed()) {
					return decision;
				}
				// Report the smallest remaining allowance when every matching policy allows the request.
				if (mostRestrictive == null || result.remaining() < mostRestrictive.remaining) mostRestrictive = decision;
			}
		}

		return mostRestrictive != null ? mostRestrictive : new RateLimitDecision(true, 0, 0, 0, 0, false);
	}

	private void recordTelemetry(ApiKey apiKey, RateLimitPolicy policy, String ip, String endpoint,
			String method, RequestTelemetry.RequestStatus status) {
		RequestTelemetry telemetry = new RequestTelemetry();
		telemetry.setApiKey(apiKey);
		telemetry.setPolicy(policy);
		telemetry.setClientIp(ip);
		telemetry.setEndpoint(endpoint);
		telemetry.setHttpMethod(method);
		telemetry.setStatus(status);
		telemetryRepository.save(telemetry);
	}

	private boolean shouldApplyPolicy(RateLimitPolicy policy, String endpoint) {
		String pattern = policy.getEndpointPattern();
		if (pattern == null || pattern.isEmpty()) return true;
		if (endpoint == null) return false;
		if (pattern.endsWith("/**")) {
			String prefix = pattern.substring(0, pattern.length() - 3);
			return endpoint.equals(prefix) || endpoint.startsWith(prefix + "/");
		}
		return endpoint.equals(pattern);
	}

	private String generateRateLimitKey(RateLimitPolicy policy, ApiKey apiKey, String endpoint, String clientIp) {
		if (RateLimitPolicy.PolicyScopeType.IP_ADDRESS.equals(policy.getScopeType())) {
			return "policy:" + policy.getId() + ":ip:" + clientIp;
		} else if (RateLimitPolicy.PolicyScopeType.ENDPOINT.equals(policy.getScopeType())) {
			return "policy:" + policy.getId() + ":endpoint:" + endpoint;
		} else if (RateLimitPolicy.PolicyScopeType.GLOBAL.equals(policy.getScopeType())) {
			return "policy:" + policy.getId() + ":global";
		}
		return "policy:" + policy.getId() + ":key:" + apiKey.getId();
	}

	public static class RateLimitDecision {
		public final boolean allowed;
		public final long limit;
		public final long remaining;
		public final long resetMillis;
		public final long retryMillis;
		public final boolean ipBlocked;

		public RateLimitDecision(boolean allowed, long limit, long remaining, long resetMillis, long retryMillis, boolean ipBlocked) {
			this.allowed = allowed;
			this.limit = limit;
			this.remaining = remaining;
			this.resetMillis = resetMillis;
			this.retryMillis = retryMillis;
			this.ipBlocked = ipBlocked;
		}
	}
}
