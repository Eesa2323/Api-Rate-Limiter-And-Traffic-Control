package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.*;

import com.example.ratelimiter.config.SecurityConfig;
import com.example.ratelimiter.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;

class SecuritySettingsTest {
	@Test
	void rejectsMissingMalformedAndShortSigningKeys() {
		assertThrows(IllegalArgumentException.class, () -> new JwtTokenProvider("", 1000));
		assertThrows(IllegalArgumentException.class, () -> new JwtTokenProvider("not-base64!", 1000));
		assertThrows(IllegalArgumentException.class, () -> new JwtTokenProvider("YWJj", 1000));
		var provider = new JwtTokenProvider(TestSecurityProperties.SECRET, 60000);
		assertTrue(provider.validateToken(provider.generateToken("test@example.com", 1L)));
	}

	@Test
	void rejectsWildcardAndMalformedCorsConfiguration() {
		var config = new SecurityConfig(null);
		for (String origin : new String[] { "*", "https://*.example.com", "https://example.com/path", "not-a-url" }) {
			assertThrows(IllegalArgumentException.class, () -> config.corsConfigurationSource(origin), origin);
		}
		assertNotNull(config.corsConfigurationSource(""));
	}
}
