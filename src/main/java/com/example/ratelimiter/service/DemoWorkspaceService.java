package com.example.ratelimiter.service;

import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.entity.RateLimitPolicy;
import com.example.ratelimiter.entity.User;
import com.example.ratelimiter.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DemoWorkspaceService {
	private final UserRepository users;
	private final ApplicationService applications;
	private final RateLimitPolicyService policies;
	private final ApiKeyService keys;

	public DemoWorkspaceService(UserRepository users, ApplicationService applications,
			RateLimitPolicyService policies, ApiKeyService keys) {
		this.users = users;
		this.applications = applications;
		this.policies = policies;
		this.keys = keys;
	}

	public record Setup(Long applicationId, String rawKey, boolean created) {}

	@Transactional
	public Setup setup(Long userId) {
		// Lock the owner so concurrent setup requests cannot create duplicate examples.
		User owner = users.findForUpdate(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
		if (Boolean.TRUE.equals(owner.getDemoInitialized())) return new Setup(null, null, false);
		Application app = applications.createApplication(owner, "Example API",
			"Ready-to-test echo and rate-limit example", null);
		policies.createPolicy(app, "Example: 5 requests per minute", "Blocks the IP after three rejected requests",
			RateLimitPolicy.RateLimitAlgorithm.SLIDING_WINDOW, 5, 60,
			RateLimitPolicy.PolicyScopeType.API_KEY, null, false, 1000, true, 15);
		ApiKeyService.GeneratedKey key = keys.generateApiKey(app, "Example key");
		owner.setDemoInitialized(true);
		users.save(owner);
		return new Setup(app.getId(), key.rawKey(), true);
	}
}
