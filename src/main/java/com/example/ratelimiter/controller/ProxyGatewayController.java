package com.example.ratelimiter.controller;

import com.example.ratelimiter.service.ratelimit.RequestCheckService;
import com.example.ratelimiter.service.ratelimit.UpstreamForwarder;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ProxyGatewayController {
	private static final Logger log = LoggerFactory.getLogger(ProxyGatewayController.class);
	private final RequestCheckService checks;
	private final UpstreamForwarder forwarder;

	public ProxyGatewayController(RequestCheckService checks, UpstreamForwarder forwarder) {
		this.checks = checks;
		this.forwarder = forwarder;
	}

	@RequestMapping(value = "/api/gateway/proxy/**", method = {
		RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE
	})
	public ResponseEntity<?> proxy(@RequestHeader(value = "X-API-Key", required = false) String apiKey,
			HttpServletRequest request) throws IOException {
		String prefix = request.getContextPath() + "/api/gateway/proxy";
		String endpoint = request.getRequestURI().substring(prefix.length());
		if (endpoint.isEmpty()) endpoint = "/";
		// Check the key and rate limits before reading or forwarding the request.
		var check = checks.checkWithApplication(apiKey, request.getMethod(), endpoint, request.getRemoteAddr());
		if (!check.response().getStatusCode().is2xxSuccessful()) return check.response();
		if (request.getContentLengthLong() > UpstreamForwarder.MAX_BODY) {
			return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).headers(check.response().getHeaders())
				.body(Map.of("error", "Request body exceeds 1 MiB"));
		}
		byte[] body;
		try {
			// Also enforce the limit for requests without a Content-Length header.
			body = UpstreamForwarder.readBounded(request.getInputStream());
		} catch (UpstreamForwarder.BodyTooLargeException ex) {
			return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).headers(check.response().getHeaders())
				.body(Map.of("error", "Request body exceeds 1 MiB"));
		}
		try {
			return forwarder.forward(check.targetUrl(), endpoint, request.getQueryString(), request.getMethod(),
				request.getContentType(), request.getHeader("Accept"), body, check.response().getHeaders());
		} catch (ResponseStatusException ex) {
			return ResponseEntity.status(ex.getStatusCode()).headers(check.response().getHeaders()).body(Map.of("error", ex.getReason()));
		} catch (IOException ex) {
			log.warn("Upstream request failed", ex);
			return ResponseEntity.status(HttpStatus.BAD_GATEWAY).headers(check.response().getHeaders())
				.body(Map.of("error", "Upstream unavailable or response exceeds 1 MiB"));
		}
	}
}
