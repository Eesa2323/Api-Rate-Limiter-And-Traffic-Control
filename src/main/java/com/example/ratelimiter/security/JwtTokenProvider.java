package com.example.ratelimiter.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.SecretKey;

@Component
public class JwtTokenProvider {

	private final SecretKey signingKey;
	private final long jwtExpirationMs;

	public JwtTokenProvider(@Value("${app.jwt.secret:}") String secret,
			@Value("${app.jwt.expiration:86400000}") long jwtExpirationMs) {
		byte[] decoded;
		try {
			decoded = Base64.getDecoder().decode(secret);
		} catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("APP_JWT_SECRET must be a Base64-encoded random key of at least 64 bytes", ex);
		}
		if (decoded.length < 64) {
			throw new IllegalArgumentException("APP_JWT_SECRET must be a Base64-encoded random key of at least 64 bytes");
		}
		// HS512 needs a sufficiently long key; fail at startup rather than using a default.
		this.signingKey = Keys.hmacShaKeyFor(decoded);
		this.jwtExpirationMs = jwtExpirationMs;
	}

	public String generateToken(String email, Long userId) {
		return generateToken(email, userId, jwtExpirationMs);
	}

	public String generateToken(String email, Long userId, long validityMillis) {
		return generateToken(email, userId, validityMillis, false);
	}

	public String generateToken(String email, Long userId, long validityMillis, boolean guest) {
		Map<String, Object> claims = new HashMap<>();
		claims.put("userId", userId);
		claims.put("email", email);
		claims.put("guest", guest);
		return createToken(claims, email, validityMillis);
	}

	private String createToken(Map<String, Object> claims, String subject, long validityMillis) {
		Date now = new Date();
		Date expiryDate = new Date(now.getTime() + validityMillis);

		return Jwts.builder()
			.setClaims(claims)
			.setSubject(subject)
			.setIssuedAt(now)
			.setExpiration(expiryDate)
			.signWith(signingKey, SignatureAlgorithm.HS512)
			.compact();
	}

	public String getEmailFromToken(String token) {
		return getAllClaimsFromToken(token).getSubject();
	}

	public Long getUserIdFromToken(String token) {
		return getAllClaimsFromToken(token).get("userId", Long.class);
	}

	public boolean validateToken(String token) {
		try {
			Jwts.parser()
				.verifyWith(signingKey)
				.build()
				.parseSignedClaims(token);
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	private Claims getAllClaimsFromToken(String token) {
		return Jwts.parser()
			.verifyWith(signingKey)
			.build()
			.parseSignedClaims(token)
			.getPayload();
	}

	public long getExpirationTimeMs() {
		return jwtExpirationMs;
	}
}
