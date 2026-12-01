package com.example.ratelimiter.controller;

import com.example.ratelimiter.dto.ApiKeyDto;
import com.example.ratelimiter.entity.ApiKey;
import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.entity.User;
import com.example.ratelimiter.security.UserPrincipal;
import com.example.ratelimiter.service.ApiKeyService;
import com.example.ratelimiter.service.ApplicationService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/applications/{appId}/keys")
public class ApiKeyController {

	private final ApiKeyService apiKeyService;
	private final ApplicationService applicationService;

	public ApiKeyController(ApiKeyService apiKeyService, ApplicationService applicationService) {
		this.apiKeyService = apiKeyService;
		this.applicationService = applicationService;
	}

	@PostMapping
	public ResponseEntity<Map<String, String>> generateKey(
			@PathVariable Long appId,
			@AuthenticationPrincipal UserPrincipal principal,
			@RequestBody Map<String, String> body) {
		// Looking up the application by owner prevents access to another user's keys.
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		ApiKeyService.GeneratedKey key = apiKeyService.generateApiKey(app, body.get("name"));
		
		// The secret is returned only at creation and must not be cached.
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of(
			"id", key.id().toString(),
			"name", key.name(),
			"rawKey", key.rawKey()
		));
	}

	@GetMapping
	public ResponseEntity<List<ApiKeyDto>> getKeys(
			@PathVariable Long appId,
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		List<ApiKey> keys = apiKeyService.getApplicationKeys(app);
		List<ApiKeyDto> dtos = keys.stream()
			.map(k -> new ApiKeyDto(k.getId(), k.getApplication().getId(), k.getName(), k.getActive(), k.getCreatedAt().toString(), k.getLastUsedAt() != null ? k.getLastUsedAt().toString() : null))
			.toList();

		return ResponseEntity.ok(dtos);
	}

	@DeleteMapping("/{keyId}")
	public ResponseEntity<Void> revokeKey(
			@PathVariable Long appId,
			@PathVariable Long keyId,
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		apiKeyService.revokeKey(keyId, app);
		return ResponseEntity.noContent().build();
	}
}
