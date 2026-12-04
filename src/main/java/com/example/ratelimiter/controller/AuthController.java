package com.example.ratelimiter.controller;

import com.example.ratelimiter.dto.AuthRequest;
import com.example.ratelimiter.dto.AuthResponse;
import com.example.ratelimiter.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import com.example.ratelimiter.service.ratelimit.DatabaseRateLimitStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;
	private final DatabaseRateLimitStore store;
	private static final Logger log = LoggerFactory.getLogger(AuthController.class);

	public AuthController(AuthService authService, DatabaseRateLimitStore store) {
		this.authService = authService;
		this.store = store;
	}

	@PostMapping("/register")
	public ResponseEntity<AuthResponse> register(@Valid @RequestBody AuthRequest request) {
		AuthResponse response = authService.register(request);
		return ResponseEntity.ok(response);
	}

	@PostMapping("/login")
	public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
		AuthResponse response = authService.login(request);
		return ResponseEntity.ok(response);
	}

	@PostMapping("/guest")
	public ResponseEntity<?> guest(HttpServletRequest request,
			@RequestParam(defaultValue = "false") boolean setup) {
		try {
			// Limit guest creation by the direct client address; behind a proxy this may be shared.
			long count = store.createGuestAttempt(request.getRemoteAddr());
			if (count > 5) return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
				.body(Map.of("error", "Guest session limit reached; try again later"));
			return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(setup ? authService.guestWithWorkspace() : authService.guest());
		} catch (DataAccessException ex) {
			log.error("Guest creation failed", ex);
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(Map.of("error", "Guest session storage is unavailable. Check the backend and retry."));
		}
	}
}
