package com.example.ratelimiter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import com.example.ratelimiter.security.JwtAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	private final JwtAuthenticationFilter jwtAuthenticationFilter;

	public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
		this.jwtAuthenticationFilter = jwtAuthenticationFilter;
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
		return config.getAuthenticationManager();
	}

	@Bean
	public CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins:}") String origins) {
		CorsConfiguration cors = new CorsConfiguration();
		List<String> allowed = new ArrayList<>();
		for (String item : origins.split(",")) {
			String origin = item.trim();
			if (origin.isEmpty()) continue;
			URI uri;
			try {
				uri = URI.create(origin);
			} catch (IllegalArgumentException ex) {
				throw new IllegalArgumentException("APP_CORS_ALLOWED_ORIGINS must contain exact HTTP(S) origins", ex);
			}
			if ((! "http".equals(uri.getScheme()) && ! "https".equals(uri.getScheme())) ||
					uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null ||
					uri.getRawFragment() != null || !uri.getRawPath().isEmpty() ||
					uri.getPort() > 65535 || origin.contains("*")) {
				throw new IllegalArgumentException("APP_CORS_ALLOWED_ORIGINS must contain exact HTTP(S) origins");
			}
			allowed.add(origin);
		}
		cors.setAllowedOrigins(allowed);
		cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-API-Key", "Accept"));
		cors.setExposedHeaders(List.of("X-RateLimit-Limit", "X-RateLimit-Remaining", "X-RateLimit-Reset", "Retry-After"));
		cors.setMaxAge(3600L);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", cors);
		return source;
	}

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http
			.csrf(csrf -> csrf.disable())
			.cors(cors -> {})
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.exceptionHandling(errors -> errors.authenticationEntryPoint(
				(request, response, exception) -> response.sendError(jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED)))
			.authorizeHttpRequests(authorize -> authorize
				// Gateway and playground requests authenticate with an API key rather than a user token.
				.requestMatchers("/api/auth/**").permitAll()
				.requestMatchers("/api/playground/**").permitAll()
				.requestMatchers("/api/gateway/demo/**").permitAll()
				.requestMatchers("/api/gateway/proxy/**").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/demo/weather").permitAll()
				.requestMatchers("/api/docs/**").permitAll()
				.requestMatchers("/").permitAll()
				.anyRequest().authenticated()
			)
			.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}
}
