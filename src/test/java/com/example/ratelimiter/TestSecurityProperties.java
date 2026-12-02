package com.example.ratelimiter;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

abstract class TestSecurityProperties {
	static final String SECRET = randomSecret();

	private static String randomSecret() {
		byte[] bytes = new byte[64];
		new SecureRandom().nextBytes(bytes);
		return Base64.getEncoder().encodeToString(bytes);
	}

	@DynamicPropertySource
	static void securityProperties(DynamicPropertyRegistry registry) {
		registry.add("app.jwt.secret", () -> SECRET);
		registry.add("app.cors.allowed-origins", () -> "https://console.example.com");
	}
}
