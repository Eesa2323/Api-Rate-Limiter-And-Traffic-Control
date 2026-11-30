package com.example.ratelimiter.security;

import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import com.example.ratelimiter.repository.UserRepository;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private final JwtTokenProvider jwtTokenProvider;
	private final UserRepository users;

	public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, UserRepository users) {
		this.jwtTokenProvider = jwtTokenProvider;
		this.users = users;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		try {
			String jwt = getJwtFromRequest(request);
			if (jwt != null && jwtTokenProvider.validateToken(jwt)) {
				String email = jwtTokenProvider.getEmailFromToken(jwt);
				Long userId = jwtTokenProvider.getUserIdFromToken(jwt);

				var user = users.findById(userId);
				// A valid signature alone is not enough if the account was disabled or the guest expired.
				if (user.isPresent() && user.get().getEmail().equals(email) && Boolean.TRUE.equals(user.get().getActive()) &&
					(user.get().getGuestExpiresAt() == null || user.get().getGuestExpiresAt().isAfter(LocalDateTime.now()))) {
					UserPrincipal userPrincipal = new UserPrincipal(userId, email, null, true);
					UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
						userPrincipal, null, userPrincipal.getAuthorities());
					SecurityContextHolder.getContext().setAuthentication(authentication);
				}
			}
		} catch (io.jsonwebtoken.JwtException | IllegalArgumentException ex) {
			logger.error("Could not set user authentication in security context", ex);
		}

		filterChain.doFilter(request, response);
	}

	private String getJwtFromRequest(HttpServletRequest request) {
		String bearerToken = request.getHeader("Authorization");
		if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
			return bearerToken.substring(7);
		}
		return null;
	}
}
