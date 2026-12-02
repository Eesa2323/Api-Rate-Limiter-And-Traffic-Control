package com.example.ratelimiter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.example.ratelimiter.controller.ProxyGatewayController;
import com.example.ratelimiter.service.ratelimit.RequestCheckService;
import com.example.ratelimiter.service.ratelimit.UpstreamForwarder;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class ProxyGatewayTest {
	@Test
	void rejectedRequestsAreNotForwarded() throws Exception {
		RequestCheckService checks = mock(RequestCheckService.class);
		UpstreamForwarder forwarder = mock(UpstreamForwarder.class);
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/gateway/proxy/items");
		request.setRemoteAddr("127.0.0.1");
		when(checks.checkWithApplication("key", "GET", "/items", "127.0.0.1"))
			.thenReturn(new RequestCheckService.CheckedRequest(
				ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error", "Rate limit exceeded")), null));
		assertEquals(429, new ProxyGatewayController(checks, forwarder).proxy("key", request).getStatusCode().value());
		verifyNoInteractions(forwarder);
	}
}
