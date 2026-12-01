package com.example.ratelimiter.controller;

import com.example.ratelimiter.entity.User;
import com.example.ratelimiter.security.UserPrincipal;
import com.example.ratelimiter.service.ApplicationService;
import com.example.ratelimiter.service.ratelimit.IpBanService;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/applications/{appId}/ip-ban")
public class IpBanController {
	private static final Logger log = LoggerFactory.getLogger(IpBanController.class);
	private final ApplicationService applications;
	private final IpBanService bans;

	public IpBanController(ApplicationService applications, IpBanService bans) {
		this.applications = applications;
		this.bans = bans;
	}

	@GetMapping
	public Map<String, Object> status(@PathVariable Long appId, @RequestParam String ip,
			@AuthenticationPrincipal UserPrincipal principal) {
		checkOwner(appId, principal);
		long millis = bans.remainingMillis(appId, ip);
		// Round up so an active ban never appears to have zero seconds remaining.
		return Map.of("ip", IpBanService.canonicalIp(ip), "blocked", millis > 0,
			"remainingSeconds", (millis + 999) / 1000);
	}

	@PostMapping
	public Map<String, Object> ban(@PathVariable Long appId, @RequestBody Map<String, Object> body,
			@AuthenticationPrincipal UserPrincipal principal) {
		checkOwner(appId, principal);
		if (!(body.get("ip") instanceof String ip) || !(body.get("durationSeconds") instanceof Number number)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "IP address and duration are required");
		}
		double duration = number.doubleValue();
		if (!Double.isFinite(duration) || duration < 1 || duration > 86400 || duration != Math.rint(duration)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duration must be an integer from 1 to 86400 seconds");
		}
		bans.ban(appId, ip, (int) duration);
		return status(appId, ip, principal);
	}

	@DeleteMapping
	public ResponseEntity<Void> unban(@PathVariable Long appId, @RequestParam String ip,
			@AuthenticationPrincipal UserPrincipal principal) {
		checkOwner(appId, principal);
		bans.unban(appId, ip);
		return ResponseEntity.noContent().build();
	}

	private void checkOwner(Long appId, UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		try {
			applications.getApplication(appId, owner);
		} catch (IllegalArgumentException ex) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
		}
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<Map<String, String>> invalidIp(IllegalArgumentException ex) {
		return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
	}

	@ExceptionHandler(DataAccessException.class)
	public ResponseEntity<Map<String, String>> storageUnavailable(DataAccessException ex) {
		log.error("IP ban operation failed", ex);
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "IP ban service unavailable"));
	}

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Map<String, String>> badRequest(ResponseStatusException ex) {
		return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", ex.getReason()));
	}
}
