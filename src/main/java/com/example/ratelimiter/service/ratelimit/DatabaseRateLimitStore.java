package com.example.ratelimiter.service.ratelimit;

import com.example.ratelimiter.entity.RateLimitPolicy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Serializes enforcement in this application instance and commits each decision
 * independently. File-backed H2 is intended for a single backend instance.
 */
@Service
public class DatabaseRateLimitStore {
	private final JdbcTemplate jdbc;
	private final TransactionTemplate transactions;

	private record State(double amount, long updated, long expires) {}
	public record Result(boolean allowed, long remaining, long resetMillis, long retryMillis) {}

	public DatabaseRateLimitStore(JdbcTemplate jdbc, PlatformTransactionManager manager) {
		this.jdbc = jdbc;
		this.transactions = new TransactionTemplate(manager);
		this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		jdbc.execute("CREATE TABLE IF NOT EXISTS limiter_state (state_key VARCHAR(64) PRIMARY KEY, amount DOUBLE PRECISION NOT NULL, updated_ms BIGINT NOT NULL, expires_ms BIGINT NOT NULL)");
		jdbc.execute("CREATE TABLE IF NOT EXISTS limiter_event (state_key VARCHAR(64) NOT NULL, event_ms BIGINT NOT NULL)");
		jdbc.execute("CREATE INDEX IF NOT EXISTS limiter_event_key_time ON limiter_event(state_key, event_ms)");
		jdbc.execute("CREATE INDEX IF NOT EXISTS limiter_state_expiry ON limiter_state(expires_ms)");
	}

	private String key(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 is unavailable", ex);
		}
	}

	private State state(String key, long now) {
		List<State> states = jdbc.query("SELECT amount, updated_ms, expires_ms FROM limiter_state WHERE state_key = ?",
			(rs, row) -> new State(rs.getDouble(1), rs.getLong(2), rs.getLong(3)), key);
		return states.isEmpty() || states.get(0).expires <= now ? null : states.get(0);
	}

	private void save(String key, double amount, long updated, long expires) {
		int changed = jdbc.update("UPDATE limiter_state SET amount = ?, updated_ms = ?, expires_ms = ? WHERE state_key = ?",
			amount, updated, expires, key);
		if (changed == 0) jdbc.update("INSERT INTO limiter_state(state_key, amount, updated_ms, expires_ms) VALUES (?, ?, ?, ?)",
			key, amount, updated, expires);
	}

	public synchronized Result check(String rawKey, RateLimitPolicy policy) {
		if (policy.getRequestsLimit() < 1 || policy.getWindowSizeSeconds() < 1)
			throw new IllegalStateException("Invalid stored policy limits");
		return transactions.execute(status -> {
			long now = System.currentTimeMillis();
			int limit = policy.getRequestsLimit();
			long window = policy.getWindowSizeSeconds() * 1000L;
			// A policy configuration change starts a fresh bucket instead of reusing old limits.
			String key = key("rate:" + rawKey + ":" + policy.getAlgorithm() + ":" + limit + ":" + window);
			if (policy.getAlgorithm() == RateLimitPolicy.RateLimitAlgorithm.SLIDING_WINDOW) {
				// Only accepted requests count toward the sliding window.
				jdbc.update("DELETE FROM limiter_event WHERE state_key = ? AND event_ms <= ?", key, now - window);
				long count = jdbc.queryForObject("SELECT COUNT(*) FROM limiter_event WHERE state_key = ?", Long.class, key);
				boolean allowed = count < limit;
				if (allowed) {
					jdbc.update("INSERT INTO limiter_event(state_key, event_ms) VALUES (?, ?)", key, now);
					count++;
				}
				save(key, 0, now, now + window);
				Long oldest = jdbc.queryForObject("SELECT MIN(event_ms) FROM limiter_event WHERE state_key = ?", Long.class, key);
				long reset = oldest == null ? now + window : oldest + window;
				return new Result(allowed, limit - count, reset, allowed ? 0 : Math.max(0, reset - now));
			}
			State state = state(key, now);
			// Refill continuously, but never let the bucket exceed its capacity.
			double tokens = state == null ? limit : Math.min(limit, state.amount + Math.max(0, now - state.updated) * (double) limit / window);
			boolean allowed = tokens >= 1;
			if (allowed) tokens -= 1;
			save(key, tokens, now, now + window);
			long reset = now + (long) Math.ceil((limit - tokens) * window / limit);
			long retry = (long) Math.ceil(Math.max(0, 1 - tokens) * window / limit);
			return new Result(allowed, (long) Math.floor(tokens), reset, retry);
		});
	}

	public synchronized long createGuestAttempt(String ip) {
		return transactions.execute(status -> {
			long now = System.currentTimeMillis();
			String key = key("guest:" + ip);
			State state = state(key, now);
			long count = state == null ? 1 : (long) state.amount + 1;
			save(key, count, now, state == null ? now + 3600000 : state.expires);
			return count;
		});
	}

	public synchronized long remainingBan(long appId, String ip) {
		long now = System.currentTimeMillis();
		State state = state(key("ban:" + appId + ":" + ip), now);
		return state == null ? 0 : Math.max(1, state.expires - now);
	}

	public synchronized long recordViolation(long appId, long policyId, String ip, int windowSeconds, int durationSeconds) {
		return transactions.execute(status -> {
			long now = System.currentTimeMillis();
			String ban = key("ban:" + appId + ":" + ip);
			State existingBan = state(ban, now);
			if (existingBan != null) return Math.max(1, existingBan.expires - now);
			// Count violations per policy, but apply the resulting ban to the whole app.
			String violation = key("violation:" + appId + ":" + ip + ":" + policyId);
			State existing = state(violation, now);
			long count = existing == null ? 1 : (long) existing.amount + 1;
			if (count >= 3) {
				jdbc.update("DELETE FROM limiter_state WHERE state_key = ?", violation);
				long duration = durationSeconds * 1000L;
				save(ban, 1, now, now + duration);
				return duration;
			}
			save(violation, count, now, existing == null ? now + windowSeconds * 1000L : existing.expires);
			return 0L;
		});
	}

	public synchronized void ban(long appId, String ip, int seconds) {
		transactions.executeWithoutResult(status -> {
			long now = System.currentTimeMillis();
			save(key("ban:" + appId + ":" + ip), 1, now, now + seconds * 1000L);
		});
	}

	public synchronized void unban(long appId, String ip) {
		jdbc.update("DELETE FROM limiter_state WHERE state_key = ?", key("ban:" + appId + ":" + ip));
	}

	@Scheduled(fixedDelay = 3600000, initialDelay = 3600000)
	public synchronized void cleanExpired() {
		transactions.executeWithoutResult(status -> {
			long now = System.currentTimeMillis();
			jdbc.update("DELETE FROM limiter_event WHERE state_key IN (SELECT state_key FROM limiter_state WHERE expires_ms <= ?)", now);
			jdbc.update("DELETE FROM limiter_state WHERE expires_ms <= ?", now);
		});
	}
}
