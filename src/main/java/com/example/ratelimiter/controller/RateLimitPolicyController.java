package com.example.ratelimiter.controller;

import com.example.ratelimiter.dto.RateLimitPolicyDto;
import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.entity.RateLimitPolicy;
import com.example.ratelimiter.entity.User;
import com.example.ratelimiter.security.UserPrincipal;
import com.example.ratelimiter.service.ApplicationService;
import com.example.ratelimiter.service.RateLimitPolicyService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/applications/{appId}/policies")
public class RateLimitPolicyController {

	private final RateLimitPolicyService policyService;
	private final ApplicationService applicationService;

	public RateLimitPolicyController(RateLimitPolicyService policyService, ApplicationService applicationService) {
		this.policyService = policyService;
		this.applicationService = applicationService;
	}

	@PostMapping
	public ResponseEntity<RateLimitPolicyDto> createPolicy(
			@PathVariable Long appId,
			@AuthenticationPrincipal UserPrincipal principal,
			@RequestBody Map<String, Object> body) {
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		PolicyInput input = readInput(body, true);
		RateLimitPolicy policy = policyService.createPolicy(app, input.name(), input.description(),
			input.algorithm(), input.limit(), input.window(), input.scope(), input.pattern(),
			input.throttling(), input.delayMs(), input.ipBlocking(), input.blockDuration());
		return ResponseEntity.ok(RateLimitPolicyDto.from(policy));
	}

	@GetMapping
	public ResponseEntity<List<RateLimitPolicyDto>> getPolicies(
			@PathVariable Long appId,
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		List<RateLimitPolicy> policies = policyService.getApplicationPolicies(app);
		return ResponseEntity.ok(policies.stream().map(RateLimitPolicyDto::from).toList());
	}

	@GetMapping("/{policyId}")
	public ResponseEntity<RateLimitPolicyDto> getPolicy(
			@PathVariable Long appId,
			@PathVariable Long policyId,
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		RateLimitPolicy policy = policyService.getPolicy(policyId, app);
		return ResponseEntity.ok(RateLimitPolicyDto.from(policy));
	}

	@PutMapping("/{policyId}")
	public ResponseEntity<RateLimitPolicyDto> updatePolicy(
			@PathVariable Long appId,
			@PathVariable Long policyId,
			@AuthenticationPrincipal UserPrincipal principal,
			@RequestBody Map<String, Object> body) {
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		PolicyInput input = readInput(body, false);
		RateLimitPolicy policy = policyService.updatePolicy(policyId, app, input.name(),
			input.description(), input.algorithm(), input.limit(), input.window(), input.scope(), input.pattern(),
			input.throttling(), input.delayMs(), input.ipBlocking(), input.blockDuration());
		return ResponseEntity.ok(RateLimitPolicyDto.from(policy));
	}

	@DeleteMapping("/{policyId}")
	public ResponseEntity<Void> deletePolicy(
			@PathVariable Long appId,
			@PathVariable Long policyId,
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		Application app = applicationService.getApplication(appId, owner);

		policyService.deletePolicy(policyId, app);
		return ResponseEntity.noContent().build();
	}

	private record PolicyInput(String name, String description, RateLimitPolicy.RateLimitAlgorithm algorithm,
			Integer limit, Integer window, RateLimitPolicy.PolicyScopeType scope, String pattern,
			Boolean throttling, Integer delayMs, Boolean ipBlocking, Integer blockDuration) {}

	private PolicyInput readInput(Map<String, Object> body, boolean create) {
		// Creates require core fields; updates can leave them unchanged.
		String name = text(body, "name", create);
		if (name != null && name.isBlank()) throw badRequest("name must not be blank");
		String description = text(body, "description", false);
		String algorithm = text(body, "algorithm", create);
		RateLimitPolicy.RateLimitAlgorithm parsed = null;
		if (algorithm != null) {
			try {
				parsed = RateLimitPolicy.RateLimitAlgorithm.valueOf(algorithm);
			} catch (IllegalArgumentException ex) {
				throw badRequest("Unknown algorithm");
			}
		}
		String scope = text(body, "scopeType", false);
		RateLimitPolicy.PolicyScopeType parsedScope = null;
		if (scope != null) {
			try {
				parsedScope = RateLimitPolicy.PolicyScopeType.valueOf(scope);
			} catch (IllegalArgumentException ex) {
				throw badRequest("Unknown policy scope");
			}
		}
		String pattern = text(body, "endpointPattern", false);
		// Only exact paths and the final /** prefix form are supported by enforcement.
		if (pattern != null && !pattern.isEmpty() &&
				(pattern.length() > 255 || !pattern.matches("/(?:[A-Za-z0-9._~%-]+(?:/[A-Za-z0-9._~%-]+)*)?(?:/\\*\\*)?"))) {
			throw badRequest("Endpoint pattern must be an absolute path, optionally ending in /**");
		}
		return new PolicyInput(name, description, parsed,
			positiveInteger(body, "requestsLimit", create), positiveInteger(body, "windowSizeSeconds", create),
			parsedScope, pattern, bool(body, "enableThrottling"), delay(body),
			bool(body, "enableIpBlocking"), blockDuration(body));
	}

	private Integer blockDuration(Map<String, Object> body) {
		Integer value = positiveInteger(body, "blockDurationSeconds", false);
		if (value != null && value > 86400) throw badRequest("blockDurationSeconds must be at most 86400");
		return value;
	}
	private Boolean bool(Map<String, Object> body, String field) {
		if (!body.containsKey(field)) return null;
		if (!(body.get(field) instanceof Boolean value)) throw badRequest(field + " must be a boolean");
		return value;
	}

	private Integer delay(Map<String, Object> body) {
		Integer value = positiveInteger(body, "throttleDelayMs", false);
		if (value != null && value > 2000) throw badRequest("throttleDelayMs must be at most 2000");
		return value;
	}
	private String text(Map<String, Object> body, String field, boolean required) {
		Object value = body.get(field);
		if (value == null && !required && !body.containsKey(field)) return null;
		if (!(value instanceof String)) throw badRequest(field + " must be a string");
		return (String) value;
	}

	private Integer positiveInteger(Map<String, Object> body, String field, boolean required) {
		Object value = body.get(field);
		if (value == null && !required && !body.containsKey(field)) return null;
		if (!(value instanceof Number)) throw badRequest(field + " must be a positive integer");
		double number = ((Number) value).doubleValue();
		if (!Double.isFinite(number) || number < 1 || number > Integer.MAX_VALUE || number != Math.rint(number)) {
			throw badRequest(field + " must be a positive integer");
		}
		return (int) number;
	}

	private ResponseStatusException badRequest(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Map<String, String>> handleInvalidInput(ResponseStatusException exception) {
		return ResponseEntity.status(exception.getStatusCode()).body(Map.of("message", exception.getReason()));
	}
}
