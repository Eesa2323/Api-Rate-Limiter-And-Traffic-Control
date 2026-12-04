package com.example.ratelimiter.security;

import com.example.ratelimiter.service.ratelimit.IpBanService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TrustedProxyFilter extends OncePerRequestFilter {
	private final boolean vercel;
	private final byte[] secret;

	public TrustedProxyFilter(@Value("${app.client-ip.mode:direct}") String mode,
			@Value("${app.vercel.origin-secret:}") String originSecret) {
		if (!mode.equals("direct") && !mode.equals("vercel")) {
			throw new IllegalArgumentException("APP_CLIENT_IP_MODE must be direct or vercel");
		}
		vercel = mode.equals("vercel");
		if (vercel && !originSecret.matches("[A-Za-z0-9_-]{43,128}")) {
			throw new IllegalArgumentException("APP_VERCEL_ORIGIN_SECRET must be a random Base64URL secret of 43 to 128 characters");
		}
		secret = originSecret.getBytes(StandardCharsets.UTF_8);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String path = request.getRequestURI().substring(request.getContextPath().length());
		if (!vercel || !(path.equals("/api") || path.startsWith("/api/"))) {
			chain.doFilter(request, response);
			return;
		}

		List<String> secrets = Collections.list(request.getHeaders("X-Origin-Secret"));
		if (secrets.size() != 1 || !MessageDigest.isEqual(secret, secrets.get(0).getBytes(StandardCharsets.UTF_8))) {
			reject(response, HttpServletResponse.SC_FORBIDDEN, "Untrusted origin");
			return;
		}

		List<String> addresses = Collections.list(request.getHeaders("X-Vercel-Forwarded-For"));
		String clientIp;
		try {
			if (addresses.size() != 1) throw new IllegalArgumentException("Missing or repeated client IP");
			clientIp = IpBanService.canonicalIp(addresses.get(0));
		} catch (IllegalArgumentException ex) {
			reject(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid trusted client IP");
			return;
		}
		// Controllers use the verified address without trusting arbitrary forwarding headers.
		chain.doFilter(new HttpServletRequestWrapper(request) {
			@Override
			public String getRemoteAddr() {
				return clientIp;
			}
		}, response);
	}

	private void reject(HttpServletResponse response, int status, String message) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json");
		response.setHeader("Cache-Control", "no-store");
		response.getWriter().write("{\"error\":\"" + message + "\"}");
	}
}
