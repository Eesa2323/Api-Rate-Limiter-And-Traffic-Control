package com.example.ratelimiter.service.ratelimit;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import jakarta.annotation.PreDestroy;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpUriRequestBase;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UpstreamForwarder {
	public static final int MAX_BODY = 1024 * 1024;
	private final CloseableHttpClient client;

	public UpstreamForwarder() {
		this(publicResolver());
	}

	static DnsResolver publicResolver() {
		return new DnsResolver() {
			@Override
			public InetAddress[] resolve(String host) throws UnknownHostException {
				// Filter the addresses used for the connection, not just a preliminary DNS lookup.
				InetAddress[] safe = Arrays.stream(InetAddress.getAllByName(host))
					.filter(UpstreamForwarder::isPublicIpv4).toArray(InetAddress[]::new);
				if (safe.length == 0) throw new UnknownHostException("No permitted public IPv4 address");
				return safe;
			}
			@Override
			public String resolveCanonicalHostname(String host) { return host; }
		};
	}

	UpstreamForwarder(DnsResolver resolver) {
		var connections = PoolingHttpClientConnectionManagerBuilder.create()
			.setDnsResolver(resolver)
			.setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(5, TimeUnit.SECONDS)
				.setSocketTimeout(5, TimeUnit.SECONDS).build())
			.setMaxConnTotal(64).setMaxConnPerRoute(16).build();
		client = HttpClients.custom().setConnectionManager(connections)
			.setDefaultRequestConfig(RequestConfig.custom().setResponseTimeout(5, TimeUnit.SECONDS)
				.setConnectionRequestTimeout(5, TimeUnit.SECONDS).setAuthenticationEnabled(false).build())
			// Do not follow redirects to a different target or carry cookies between callers.
			.disableRedirectHandling().disableAutomaticRetries().disableCookieManagement()
			.disableContentCompression().build();
	}

	@PreDestroy
	public void close() throws IOException {
		client.close();
	}

	public ResponseEntity<byte[]> forward(String target, String endpoint, String query, String method,
			String contentType, String accept, byte[] body, HttpHeaders quotaHeaders) throws IOException {
		URI uri = targetUri(target, endpoint, query);
		HttpUriRequestBase request = new HttpUriRequestBase(method, uri);
		if (accept != null) request.setHeader("Accept", accept);
		if (body.length > 0) {
			request.setEntity(new ByteArrayEntity(body, ContentType.APPLICATION_OCTET_STREAM));
			if (contentType != null) request.setHeader("Content-Type", contentType);
		}
		return client.execute(request, response -> {
			byte[] bytes = response.getEntity() == null ? new byte[0] : readBounded(response.getEntity().getContent());
			HttpHeaders headers = new HttpHeaders();
			headers.putAll(quotaHeaders);
			var upstreamType = response.getFirstHeader("Content-Type");
			if (upstreamType != null) headers.set(HttpHeaders.CONTENT_TYPE, upstreamType.getValue());
			return ResponseEntity.status(response.getCode()).headers(headers).body(bytes);
		});
	}

	public static byte[] readBounded(InputStream stream) throws IOException {
		byte[] body = stream.readNBytes(MAX_BODY + 1);
		if (body.length > MAX_BODY) throw new BodyTooLargeException();
		return body;
	}

	public static class BodyTooLargeException extends IOException {
		public BodyTooLargeException() { super("Body exceeds 1 MiB"); }
	}

	static URI targetUri(String target, String endpoint, String query) {
		try {
			URI base = URI.create(target == null ? "" : target);
			String host = base.getHost();
			if (!("http".equalsIgnoreCase(base.getScheme()) || "https".equalsIgnoreCase(base.getScheme()))
				|| host == null || !host.matches("(?i)[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.[a-z]{2,}")
				|| base.getUserInfo() != null || base.getRawQuery() != null || base.getRawFragment() != null
				|| base.getPort() > 65535) throw new IllegalArgumentException();
			String basePath = base.getRawPath();
			if (basePath.endsWith("/")) basePath = basePath.substring(0, basePath.length() - 1);
			String path = endpoint.isEmpty() ? "/" : endpoint;
			// Reject traversal and encoded separators before joining the path to the configured base.
			if (!path.startsWith("/") || path.contains("\\") || path.contains("..")
					|| path.matches("(?i).*%(2e|2f|5c|25).*")) throw new IllegalArgumentException();
			return URI.create(base.getScheme() + "://" + base.getRawAuthority() + basePath + path
				+ (query == null ? "" : "?" + query));
		} catch (IllegalArgumentException ex) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
				"Target must be a public HTTP(S) hostname without credentials, query or fragment; path must not contain traversal");
		}
	}

	static boolean isPublicIpv4(InetAddress address) {
		if (!(address instanceof Inet4Address)) return false;
		byte[] b = address.getAddress();
		int a = b[0] & 255, c = b[1] & 255, d = b[2] & 255;
		if (a == 0 || a == 10 || a == 127 || a >= 224) return false;
		if (a == 100 && c >= 64 && c <= 127) return false;
		if (a == 169 && c == 254 || a == 172 && c >= 16 && c <= 31 || a == 192 && c == 168) return false;
		if (a == 192 && c == 0 && (d == 0 || d == 2) || a == 192 && c == 88 && d == 99) return false;
		if (a == 198 && (c == 18 || c == 19 || c == 51 && d == 100)) return false;
		if (a == 203 && c == 0 && d == 113) return false;
		return true;
	}
}
