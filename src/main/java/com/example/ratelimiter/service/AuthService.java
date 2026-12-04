package com.example.ratelimiter.service;

import com.example.ratelimiter.dto.AuthRequest;
import com.example.ratelimiter.dto.AuthResponse;
import com.example.ratelimiter.entity.User;
import com.example.ratelimiter.repository.UserRepository;
import com.example.ratelimiter.security.JwtTokenProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenProvider jwtTokenProvider;
	private final DemoWorkspaceService demoWorkspaceService;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtTokenProvider jwtTokenProvider,
			DemoWorkspaceService demoWorkspaceService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenProvider = jwtTokenProvider;
		this.demoWorkspaceService = demoWorkspaceService;
	}

	public AuthResponse register(AuthRequest request) {
		if (userRepository.existsByEmail(request.getEmail())) {
			throw new IllegalArgumentException("Email already registered");
		}

		User user = new User();
		user.setEmail(request.getEmail());
		user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
		user.setActive(true);

		User savedUser = userRepository.save(user);
		String token = jwtTokenProvider.generateToken(savedUser.getEmail(), savedUser.getId());

		return new AuthResponse(token, "Bearer", jwtTokenProvider.getExpirationTimeMs());
	}

	public AuthResponse login(AuthRequest request) {
		Optional<User> userOpt = userRepository.findByEmail(request.getEmail());
		if (userOpt.isEmpty()) {
			throw new BadCredentialsException("Invalid email or password");
		}

		User user = userOpt.get();
		// Guest accounts are temporary and cannot be used for password login.
		if (!user.getActive() || user.getGuestExpiresAt() != null) {
			throw new IllegalStateException("User account is inactive");
		}

		if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
			throw new BadCredentialsException("Invalid email or password");
		}

		String token = jwtTokenProvider.generateToken(user.getEmail(), user.getId());
		return new AuthResponse(token, "Bearer", jwtTokenProvider.getExpirationTimeMs());
	}

	@Transactional
	public AuthResponse guest() {
		return guestToken(createGuest());
	}

	public record GuestWorkspace(AuthResponse auth, DemoWorkspaceService.Setup demo) {}

	@Transactional
	public GuestWorkspace guestWithWorkspace() {
		User user = createGuest();
		return new GuestWorkspace(guestToken(user), demoWorkspaceService.setup(user.getId()));
	}

	private User createGuest() {
		User user = new User();
		user.setEmail("guest-" + UUID.randomUUID() + "@guest.invalid");
		// Guests cannot log in with a password; this is deliberately not a valid bcrypt hash.
		user.setPasswordHash("!guest");
		user.setGuestExpiresAt(LocalDateTime.now().plusHours(24));
		return userRepository.save(user);
	}

	private AuthResponse guestToken(User user) {
		return new AuthResponse(jwtTokenProvider.generateToken(user.getEmail(), user.getId(), 86400000L, true), "Bearer", 86400000L);
	}
}
