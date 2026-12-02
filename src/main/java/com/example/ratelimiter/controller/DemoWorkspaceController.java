package com.example.ratelimiter.controller;

import com.example.ratelimiter.security.UserPrincipal;
import com.example.ratelimiter.service.DemoWorkspaceService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoWorkspaceController {
	private final DemoWorkspaceService demo;

	public DemoWorkspaceController(DemoWorkspaceService demo) { this.demo = demo; }

	@PostMapping("/api/demo/setup")
	public ResponseEntity<DemoWorkspaceService.Setup> setup(@AuthenticationPrincipal UserPrincipal principal) {
		// The first setup response can contain an example key secret; do not cache it.
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(demo.setup(principal.getId()));
	}
}
