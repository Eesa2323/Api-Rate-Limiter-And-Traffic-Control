package com.example.ratelimiter.controller;

import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.dto.ApplicationDto;
import com.example.ratelimiter.entity.User;
import com.example.ratelimiter.security.UserPrincipal;
import com.example.ratelimiter.service.ApplicationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

	private final ApplicationService applicationService;

	public ApplicationController(ApplicationService applicationService) {
		this.applicationService = applicationService;
	}

	@PostMapping
	public ResponseEntity<ApplicationDto> createApplication(
			@AuthenticationPrincipal UserPrincipal principal,
			@RequestBody Map<String, String> body) {
		User owner = new User();
		owner.setId(principal.getId());
		
		Application app = applicationService.createApplication(owner, body.get("name"), body.get("description"), body.get("baseTargetUrl"));
		return ResponseEntity.ok(ApplicationDto.from(app));
	}

	@GetMapping
	public ResponseEntity<List<ApplicationDto>> getApplications(
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		
		List<Application> apps = applicationService.getUserApplications(owner);
		return ResponseEntity.ok(apps.stream().map(ApplicationDto::from).toList());
	}

	@GetMapping("/{appId}")
	public ResponseEntity<ApplicationDto> getApplication(
			@PathVariable Long appId,
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		
		Application app = applicationService.getApplication(appId, owner);
		return ResponseEntity.ok(ApplicationDto.from(app));
	}

	@PutMapping("/{appId}")
	public ResponseEntity<ApplicationDto> updateApplication(
			@PathVariable Long appId,
			@AuthenticationPrincipal UserPrincipal principal,
			@RequestBody Map<String, String> body) {
		User owner = new User();
		owner.setId(principal.getId());
		
		Application app = applicationService.updateApplication(appId, owner, body.get("name"), body.get("description"), body.get("baseTargetUrl"));
		return ResponseEntity.ok(ApplicationDto.from(app));
	}

	@DeleteMapping("/{appId}")
	public ResponseEntity<Void> deleteApplication(
			@PathVariable Long appId,
			@AuthenticationPrincipal UserPrincipal principal) {
		User owner = new User();
		owner.setId(principal.getId());
		
		applicationService.deleteApplication(appId, owner);
		return ResponseEntity.noContent().build();
	}
}
