package com.example.ratelimiter.service;

import com.example.ratelimiter.repository.ApiKeyRepository;
import com.example.ratelimiter.repository.ApplicationRepository;
import com.example.ratelimiter.repository.RateLimitPolicyRepository;
import com.example.ratelimiter.repository.RequestTelemetryRepository;
import com.example.ratelimiter.repository.UserRepository;
import java.time.LocalDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GuestCleanupService {
	private final UserRepository users;
	private final ApplicationRepository apps;
	private final ApiKeyRepository keys;
	private final RateLimitPolicyRepository policies;
	private final RequestTelemetryRepository events;

	public GuestCleanupService(UserRepository users, ApplicationRepository apps, ApiKeyRepository keys,
			RateLimitPolicyRepository policies, RequestTelemetryRepository events) {
		this.users = users;
		this.apps = apps;
		this.keys = keys;
		this.policies = policies;
		this.events = events;
	}

	@Scheduled(fixedDelay = 3600000, initialDelay = 3600000)
	@Transactional
	public void cleanExpiredGuests() {
		for (var user : users.findByGuestExpiresAtBefore(LocalDateTime.now())) {
			Long id = user.getId();
			// Remove dependent records before their application and owner.
			events.deleteByOwnerId(id);
			keys.deleteByOwnerId(id);
			policies.deleteByOwnerId(id);
			apps.deleteByOwnerId(id);
			users.delete(user);
		}
	}
}
