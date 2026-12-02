package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.example.ratelimiter.entity.ApiKey;
import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.entity.RateLimitPolicy;
import com.example.ratelimiter.entity.RequestTelemetry;
import com.example.ratelimiter.repository.RateLimitPolicyRepository;
import com.example.ratelimiter.repository.RequestTelemetryRepository;
import com.example.ratelimiter.service.ratelimit.RateLimitEnforcementService;
import com.example.ratelimiter.service.ratelimit.DatabaseRateLimitStore;
import com.example.ratelimiter.service.ratelimit.IpBanService;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PolicyScopeTest {
	private final RateLimitPolicyRepository policies = mock(RateLimitPolicyRepository.class);
	private final RequestTelemetryRepository events = mock(RequestTelemetryRepository.class);
	private final DatabaseRateLimitStore limiter = mock(DatabaseRateLimitStore.class);
	private final IpBanService bans = mock(IpBanService.class);
	private final RateLimitEnforcementService service = new RateLimitEnforcementService(policies, events, limiter, bans);

	private RateLimitPolicy policy(long id, RateLimitPolicy.PolicyScopeType scope, String pattern) {
		RateLimitPolicy policy = new RateLimitPolicy();
		policy.setId(id);
		policy.setScopeType(scope);
		policy.setEndpointPattern(pattern);
		policy.setRequestsLimit(5);
		return policy;
	}

	@Test
	void matchesExactAndPrefixPathsAtSegmentBoundaries() {
		Application app = new Application();
		app.setId(1L);
		ApiKey key = new ApiKey();
		key.setId(7L);
		key.setApplication(app);
		RateLimitPolicy exact = policy(1, RateLimitPolicy.PolicyScopeType.API_KEY, "/v1");
		RateLimitPolicy prefix = policy(2, RateLimitPolicy.PolicyScopeType.GLOBAL, "/v1/**");
		when(policies.findByApplicationAndActive(app, true)).thenReturn(new ArrayList<>(List.of(prefix, exact)));
		when(limiter.check(anyString(), any())).thenReturn(new DatabaseRateLimitStore.Result(true, 4, 1000, 0));

		service.checkRateLimit(key, "/v1", "127.0.0.1", "GET");
		service.checkRateLimit(key, "/v1/items", "127.0.0.1", "GET");
		service.checkRateLimit(key, "/v10", "127.0.0.1", "GET");
		verify(limiter, times(1)).check("policy:1:key:7", exact);
		verify(limiter, times(2)).check("policy:2:global", prefix);
		verifyNoMoreInteractions(limiter);
	}

	@Test
	void scopesGenerateDistinctSharedQuotaKeysAndStopOnRejection() {
		Application app = new Application();
		app.setId(1L);
		ApiKey key = new ApiKey();
		key.setId(42L);
		key.setApplication(app);
		RateLimitPolicy byIp = policy(1, RateLimitPolicy.PolicyScopeType.IP_ADDRESS, null);
		RateLimitPolicy byPath = policy(2, RateLimitPolicy.PolicyScopeType.ENDPOINT, null);
		RateLimitPolicy byKey = policy(3, RateLimitPolicy.PolicyScopeType.API_KEY, null);
		when(policies.findByApplicationAndActive(app, true))
			.thenReturn(new ArrayList<>(List.of(byKey, byPath, byIp)));
		when(limiter.check(anyString(), any())).thenReturn(new DatabaseRateLimitStore.Result(true, 4, 1000, 0));
		when(limiter.check("policy:2:endpoint:/weather", byPath))
			.thenReturn(new DatabaseRateLimitStore.Result(false, 0, 1000, 500));

		assertFalse(service.checkRateLimit(key, "/weather", "192.0.2.1", "GET").allowed);
		var order = inOrder(limiter);
		order.verify(limiter).check("policy:1:ip:192.0.2.1", byIp);
		order.verify(limiter).check("policy:2:endpoint:/weather", byPath);
		verify(limiter, never()).check(anyString(), eq(byKey));
	}

	@Test
	void throttlingRetriesOnlyWhenCapacityMayReturnWithinTheWait() {
		Application app = new Application();
		app.setId(1L);
		ApiKey key = new ApiKey();
		key.setId(42L);
		key.setApplication(app);
		RateLimitPolicy policy = policy(1, RateLimitPolicy.PolicyScopeType.API_KEY, null);
		policy.setEnableThrottling(true);
		policy.setThrottleDelayMs(500);
		when(policies.findByApplicationAndActive(app, true)).thenReturn(new ArrayList<>(List.of(policy)));
		when(limiter.check(anyString(), eq(policy)))
			.thenReturn(new DatabaseRateLimitStore.Result(false, 0, 1000, 1))
			.thenReturn(new DatabaseRateLimitStore.Result(true, 4, 1000, 0))
			.thenReturn(new DatabaseRateLimitStore.Result(false, 0, 1000, 1000));

		assertTrue(service.checkRateLimit(key, "/weather", "192.0.2.1", "GET").allowed);
		assertFalse(service.checkRateLimit(key, "/weather", "192.0.2.1", "GET").allowed);
		verify(limiter, times(3)).check(anyString(), eq(policy));
		ArgumentCaptor<RequestTelemetry> captured = ArgumentCaptor.forClass(RequestTelemetry.class);
		verify(events, times(2)).save(captured.capture());
		assertEquals(RequestTelemetry.RequestStatus.THROTTLED, captured.getAllValues().get(0).getStatus());
		assertEquals(RequestTelemetry.RequestStatus.RATE_LIMITED, captured.getAllValues().get(1).getStatus());
	}

	@Test
	void blockedIpSkipsPoliciesAndRecordsTelemetry() {
		Application app = new Application();
		app.setId(5L);
		ApiKey key = new ApiKey();
		key.setApplication(app);
		when(bans.remainingMillis(5L, "127.0.0.1")).thenReturn(3000L);
		var decision = service.checkRateLimit(key, "/weather", "127.0.0.1", "GET");
		assertFalse(decision.allowed);
		assertTrue(decision.ipBlocked);
		assertEquals(3000, decision.retryMillis);
		verifyNoInteractions(limiter, policies);
		ArgumentCaptor<RequestTelemetry> event = ArgumentCaptor.forClass(RequestTelemetry.class);
		verify(events).save(event.capture());
		assertEquals(RequestTelemetry.RequestStatus.IP_BLOCKED, event.getValue().getStatus());
	}

	@Test
	void rejectedPolicyCreatesBanAfterViolationThreshold() {
		Application app = new Application();
		app.setId(5L);
		ApiKey key = new ApiKey();
		key.setId(7L);
		key.setApplication(app);
		RateLimitPolicy policy = policy(3, RateLimitPolicy.PolicyScopeType.API_KEY, null);
		policy.setEnableIpBlocking(true);
		policy.setWindowSizeSeconds(60);
		policy.setBlockDurationSeconds(300);
		when(policies.findByApplicationAndActive(app, true)).thenReturn(new ArrayList<>(List.of(policy)));
		when(limiter.check(anyString(), eq(policy))).thenReturn(new DatabaseRateLimitStore.Result(false, 0, 1000, 50));
		when(bans.recordViolation(5L, 3L, "127.0.0.1", 60, 300)).thenReturn(300000L);
		var decision = service.checkRateLimit(key, "/weather", "127.0.0.1", "GET");
		assertTrue(decision.ipBlocked);
		assertEquals(300000L, decision.retryMillis);
		ArgumentCaptor<RequestTelemetry> event = ArgumentCaptor.forClass(RequestTelemetry.class);
		verify(events).save(event.capture());
		assertEquals(RequestTelemetry.RequestStatus.IP_BLOCKED, event.getValue().getStatus());
	}
}
