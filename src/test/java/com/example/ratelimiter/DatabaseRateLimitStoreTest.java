package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.*;

import com.example.ratelimiter.entity.RateLimitPolicy;
import com.example.ratelimiter.service.ratelimit.DatabaseRateLimitStore;
import com.example.ratelimiter.service.ratelimit.IpBanService;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class DatabaseRateLimitStoreTest {
	@TempDir Path temp;

	private DatabaseRateLimitStore open() {
		var dataSource = new DriverManagerDataSource("jdbc:h2:file:" + temp.resolve("state"), "sa", "");
		return new DatabaseRateLimitStore(new JdbcTemplate(dataSource), new DataSourceTransactionManager(dataSource));
	}

	private RateLimitPolicy policy(RateLimitPolicy.RateLimitAlgorithm algorithm) {
		var policy = new RateLimitPolicy();
		policy.setAlgorithm(algorithm);
		policy.setRequestsLimit(5);
		policy.setWindowSizeSeconds(600);
		return policy;
	}

	@Test
	void stateSurvivesReopeningDatabaseAndExpiresNormally() throws Exception {
		var first = open();
		var sliding = policy(RateLimitPolicy.RateLimitAlgorithm.SLIDING_WINDOW);
		for (int i = 0; i < 5; i++) assertTrue(first.check("key", sliding).allowed());
		for (var algorithm : RateLimitPolicy.RateLimitAlgorithm.values()) {
			if (algorithm == RateLimitPolicy.RateLimitAlgorithm.SLIDING_WINDOW) continue;
			for (int i = 0; i < 5; i++) assertTrue(first.check("key", policy(algorithm)).allowed());
		}
		assertEquals(1, first.createGuestAttempt("127.0.0.1"));
		var bans = new IpBanService(first);
		assertEquals(0, bans.recordViolation(1, 2, "::1", 60, 2));
		assertEquals(0, bans.recordViolation(1, 2, "::1", 60, 2));

		var reopened = open();
		assertFalse(reopened.check("key", sliding).allowed());
		for (var algorithm : RateLimitPolicy.RateLimitAlgorithm.values()) {
			if (algorithm != RateLimitPolicy.RateLimitAlgorithm.SLIDING_WINDOW)
				assertFalse(reopened.check("key", policy(algorithm)).allowed());
		}
		assertEquals(2, reopened.createGuestAttempt("127.0.0.1"));
		var reopenedBans = new IpBanService(reopened);
		assertTrue(reopenedBans.recordViolation(1, 2, "::1", 60, 2) > 0);
		assertTrue(new IpBanService(open()).remainingMillis(1, "0:0:0:0:0:0:0:1") > 0);
		Thread.sleep(2200);
		assertEquals(0, reopenedBans.remainingMillis(1, "::1"));
		var shortWindow = policy(RateLimitPolicy.RateLimitAlgorithm.SLIDING_WINDOW);
		shortWindow.setRequestsLimit(1);
		shortWindow.setWindowSizeSeconds(1);
		assertTrue(reopened.check("short", shortWindow).allowed());
		assertFalse(reopened.check("short", shortWindow).allowed());
		Thread.sleep(1100);
		assertTrue(reopened.check("short", shortWindow).allowed());
	}

	@Test
	void concurrentChecksNeverExceedLimitForEachAlgorithm() throws Exception {
		var store = open();
		for (var algorithm : RateLimitPolicy.RateLimitAlgorithm.values()) {
			var pool = Executors.newFixedThreadPool(16);
			var start = new CountDownLatch(1);
			var futures = new ArrayList<Future<Boolean>>();
			try {
				for (int i = 0; i < 16; i++) futures.add(pool.submit(() -> {
					start.await();
					return store.check("concurrent", policy(algorithm)).allowed();
				}));
				start.countDown();
				int allowed = 0;
				for (var future : futures) if (future.get()) allowed++;
				assertEquals(5, allowed, algorithm.toString());
			} finally {
				start.countDown();
				pool.shutdownNow();
			}
		}
	}
}
