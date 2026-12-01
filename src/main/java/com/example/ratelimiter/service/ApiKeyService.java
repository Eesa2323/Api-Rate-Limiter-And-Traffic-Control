package com.example.ratelimiter.service;

import com.example.ratelimiter.entity.ApiKey;
import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.repository.ApiKeyRepository;
import com.example.ratelimiter.util.ApiKeyGenerator;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ApiKeyService {

	private final ApiKeyRepository apiKeyRepository;
	private final PasswordEncoder passwordEncoder;

	public ApiKeyService(ApiKeyRepository apiKeyRepository, PasswordEncoder passwordEncoder) {
		this.apiKeyRepository = apiKeyRepository;
		this.passwordEncoder = passwordEncoder;
	}

	public record GeneratedKey(Long id, String name, String rawKey) {}

	@Transactional
	public GeneratedKey generateApiKey(Application application, String name) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("Key name is required");
		}
		String secret = ApiKeyGenerator.generateRandomKey();

		ApiKey apiKey = new ApiKey();
		apiKey.setApplication(application);
		apiKey.setName(name);
		apiKey.setKeyHash(passwordEncoder.encode(secret));
		apiKey.setActive(true);
		apiKey.setCreatedAt(LocalDateTime.now());

		ApiKey saved = apiKeyRepository.save(apiKey);
		return new GeneratedKey(saved.getId(), saved.getName(), saved.getId() + "." + secret);
	}

	@Transactional
	public Optional<ApiKey> authenticate(String rawKey) {
		if (rawKey == null) return Optional.empty();
		// Keep accepting older unprefixed keys while new keys use an ID and password hash.
		if (rawKey.matches("[A-Za-z0-9_-]{43}")) {
			return apiKeyRepository.findByKeyHashAndActive(ApiKeyGenerator.hashKey(rawKey), true)
				.filter(key -> Boolean.TRUE.equals(key.getApplication().getActive()))
				.filter(this::ownerActive)
				.map(this::updateLastUsed);
		}
		if (!rawKey.matches("[1-9][0-9]{0,18}\\.[A-Za-z0-9_-]{43}")) {
			return Optional.empty();
		}
		int separator = rawKey.indexOf('.');
		long id;
		try {
			id = Long.parseLong(rawKey.substring(0, separator));
		} catch (NumberFormatException ex) {
			return Optional.empty();
		}
		return apiKeyRepository.findById(id)
			.filter(key -> Boolean.TRUE.equals(key.getActive()))
			.filter(key -> Boolean.TRUE.equals(key.getApplication().getActive()))
			.filter(this::ownerActive)
			.filter(key -> passwordEncoder.matches(rawKey.substring(separator + 1), key.getKeyHash()))
			.map(this::updateLastUsed);
	}

	private boolean ownerActive(ApiKey key) {
		var owner = key.getApplication().getOwner();
		return Boolean.TRUE.equals(owner.getActive()) &&
			(owner.getGuestExpiresAt() == null || owner.getGuestExpiresAt().isAfter(LocalDateTime.now()));
	}

	private ApiKey updateLastUsed(ApiKey key) {
		key.setLastUsedAt(LocalDateTime.now());
		return apiKeyRepository.save(key);
	}

	public List<ApiKey> getApplicationKeys(Application application) {
		return apiKeyRepository.findByApplicationAndActive(application, true);
	}

	public ApiKey getKey(Long keyId, Application application) {
		return apiKeyRepository.findByIdAndApplication(keyId, application)
			.orElseThrow(() -> new IllegalArgumentException("API key not found"));
	}

	public void revokeKey(Long keyId, Application application) {
		ApiKey key = getKey(keyId, application);
		key.setActive(false);
		key.setRevokedAt(LocalDateTime.now());
		apiKeyRepository.save(key);
	}

	public ApiKey validateAndUpdateLastUsed(String keyHash, Application application) {
		ApiKey key = apiKeyRepository.findByKeyHashAndApplicationAndActive(keyHash, application, true)
			.orElseThrow(() -> new IllegalArgumentException("Invalid API key"));
		
		key.setLastUsedAt(LocalDateTime.now());
		return apiKeyRepository.save(key);
	}
}
