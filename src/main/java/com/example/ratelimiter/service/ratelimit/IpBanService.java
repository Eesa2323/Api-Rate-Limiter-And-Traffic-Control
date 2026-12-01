package com.example.ratelimiter.service.ratelimit;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.springframework.stereotype.Service;

@Service
public class IpBanService {
	private final DatabaseRateLimitStore store;

	public IpBanService(DatabaseRateLimitStore store) {
		this.store = store;
	}

	public long remainingMillis(long appId, String ip) {
		return store.remainingBan(appId, canonicalIp(ip));
	}

	public long recordViolation(long appId, long policyId, String ip, int windowSeconds, int durationSeconds) {
		if (windowSeconds < 1 || durationSeconds < 1 || durationSeconds > 86400) {
			throw new IllegalStateException("Invalid IP ban policy settings");
		}
		return store.recordViolation(appId, policyId, canonicalIp(ip), windowSeconds, durationSeconds);
	}

	public void ban(long appId, String ip, int durationSeconds) {
		if (durationSeconds < 1 || durationSeconds > 86400) throw new IllegalArgumentException("Duration must be between 1 and 86400 seconds");
		store.ban(appId, canonicalIp(ip), durationSeconds);
	}

	public void unban(long appId, String ip) {
		store.unban(appId, canonicalIp(ip));
	}

	public static String canonicalIp(String value) {
		if (value == null || value.length() > 45 || value.isEmpty()) throw new IllegalArgumentException("Enter a valid IPv4 or IPv6 address");
		// Accept only IP literals before calling getByName, so it cannot resolve hostnames.
		if (value.indexOf(':') < 0) {
			String[] parts = value.split("\\.", -1);
			if (parts.length != 4) throw new IllegalArgumentException("Enter a valid IPv4 or IPv6 address");
			for (String part : parts) {
				if (!part.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(part) > 255) {
					throw new IllegalArgumentException("Enter a valid IPv4 or IPv6 address");
				}
			}
		} else if (!value.matches("[0-9a-fA-F:.]+")) {
			throw new IllegalArgumentException("Enter a valid IPv4 or IPv6 address");
		}
		try {
			return InetAddress.getByName(value).getHostAddress();
		} catch (UnknownHostException ex) {
			throw new IllegalArgumentException("Enter a valid IPv4 or IPv6 address", ex);
		}
	}
}
