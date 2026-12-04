package com.example.ratelimiter.security;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TrustedProxyFilterTest {
	private static final String SECRET = "a".repeat(43);

	@Test
	void directModeIgnoresSpoofedHeaders() throws ServletException, IOException {
		var request = new MockHttpServletRequest("GET", "/api/playground/request");
		request.setRemoteAddr("127.0.0.1");
		request.addHeader("X-Vercel-Forwarded-For", "192.0.2.1");
		var chain = new MockFilterChain();
		new TrustedProxyFilter("direct", "").doFilter(request, new MockHttpServletResponse(), chain);
		assertEquals("127.0.0.1", chain.getRequest().getRemoteAddr());
	}

	@Test
	void vercelModeUsesAuthenticatedAddress() throws ServletException, IOException {
		var request = new MockHttpServletRequest("GET", "/api/playground/request");
		request.setRemoteAddr("127.0.0.1");
		request.addHeader("X-Origin-Secret", SECRET);
		request.addHeader("X-Vercel-Forwarded-For", "2001:db8::1");
		var chain = new MockFilterChain();
		new TrustedProxyFilter("vercel", SECRET).doFilter(request, new MockHttpServletResponse(), chain);
		assertEquals("2001:db8:0:0:0:0:0:1", chain.getRequest().getRemoteAddr());
	}

	@Test
	void rejectsMissingWrongAndRepeatedSecrets() throws ServletException, IOException {
		for (String[] values : new String[][] { {}, { "wrong" }, { SECRET, SECRET } }) {
			var request = new MockHttpServletRequest("GET", "/api/auth/guest");
			for (String value : values) request.addHeader("X-Origin-Secret", value);
			request.addHeader("X-Vercel-Forwarded-For", "192.0.2.1");
			var response = new MockHttpServletResponse();
			var chain = new MockFilterChain();
			new TrustedProxyFilter("vercel", SECRET).doFilter(request, response, chain);
			assertEquals(403, response.getStatus());
			assertNull(chain.getRequest());
		}
	}

	@Test
	void rejectsMissingMalformedAndRepeatedAddresses() throws ServletException, IOException {
		for (String[] values : new String[][] { {}, { "example.com" }, { "192.0.2.1, 192.0.2.2" }, { "192.0.2.1", "192.0.2.2" } }) {
			var request = new MockHttpServletRequest("GET", "/api/auth/guest");
			request.addHeader("X-Origin-Secret", SECRET);
			for (String value : values) request.addHeader("X-Vercel-Forwarded-For", value);
			var response = new MockHttpServletResponse();
			var chain = new MockFilterChain();
			new TrustedProxyFilter("vercel", SECRET).doFilter(request, response, chain);
			assertEquals(400, response.getStatus());
			assertNull(chain.getRequest());
		}
	}

	@Test
	void rejectsInvalidConfiguration() {
		assertThrows(IllegalArgumentException.class, () -> new TrustedProxyFilter("vercel", ""));
		assertThrows(IllegalArgumentException.class, () -> new TrustedProxyFilter("unknown", SECRET));
	}
}
