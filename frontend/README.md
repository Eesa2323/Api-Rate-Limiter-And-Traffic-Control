# Throttle console — Windows CMD

Development console for the existing Spring Boot rate limiter. Sample telemetry is labelled and kept separate from real analytics.

## Start

1. Provide a persistent signing secret. Generate 64 cryptographically random bytes and Base64-encode them; store the result in your deployment's secret manager as `APP_JWT_SECRET`. The backend refuses to start without a valid key. For a local PowerShell session, generate one with:

   ```powershell
   $bytes = New-Object byte[] 64
   $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
   $env:APP_JWT_SECRET = [Convert]::ToBase64String($bytes)
   ```

   This only sets the value in that terminal. Save it securely outside the project if sessions must remain valid across restarts, and restore it into the environment before starting the backend. Never commit or publish it. Changing it invalidates existing tokens; the former hard-coded key is no longer accepted.

2. Start the backend in the same terminal. No Redis or Docker is required. The backend defaults to port 8080; the frontend proxy defaults to **8081**. From the project root:

   ```powershell
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
   ```

3. In another terminal:

   ```cmd
   cd C:\Users\Eesa\Documents\rate-limiter-java\frontend
   npm install
   npm run dev
   ```

4. Open the local URL printed by Vite. To use a different backend, set the proxy target **before starting** Vite:

   ```cmd
   set VITE_BACKEND_URL=http://localhost:8080
   npm run dev
   ```

The app starts in an isolated 24-hour guest workspace. Use **Sign in** or **Sign up** in the top navigation to open a separate account workspace; guest data is not transferred. Each workspace gets its own Example API, key and sliding-window policy (5 requests per minute, with a 15-second IP ban after three rejections). The example key is prefilled in the playground and stored only in this browser tab's session storage; generate a new key if it is lost. Guest accounts and their database data are removed after expiry by the hourly cleanup job, including after a restart. Guest creation is limited to five per client IP per hour. Without trusted proxy configuration, this limit may affect users sharing a proxy.

The console creates a guest and its example workspace in one request. Deploy the backend before the frontend when updating an existing installation. A stopped backend still needs time to start before it can answer.

The database is stored in `data/rate-limiter.mv.db` relative to the backend's working directory. Accounts, applications, analytics and unexpired rate limits and bans survive a normal restart. Start the backend from the same directory each time. Back up the database safely with the backend stopped. Data previously stored in the in-memory database cannot be recovered after that process has stopped. Raw API key secrets are not recoverable from the database.

The example uses the built-in protected echo rather than an upstream URL. Real analytics start empty; the dashboard also shows a separate, clearly labelled sample that is not stored or included in real totals. To test a public upstream, configure your own target as described below.
The Applications panel displays the built-in test gateway base URL for each application. Append a path such as `/weather` and send its API key in `X-API-Key`; this base URL is separate from the optional upstream target used by the forwarding gateway.

Build and run focused tests with `npm run build` and `npm test`. Vite's proxy is development-only; a production deployment requires its own same-origin `/api` reverse proxy. Tokens are stored in browser local storage until sign-out or expiry and are accessible to scripts on the page.

To run the persistent storage and concurrency tests, from the project root in CMD:

```cmd
mvnw.cmd -Dtest=DatabaseRateLimitStoreTest,IpBanFlowTest test
```

## Test API

With the backend running, `GET http://localhost:8081/api/demo/weather` returns sample weather JSON without authentication. Create an application named `Weather API` to test policies with the playground or the protected echo gateway. The demo weather endpoint itself is not rate-limited, and localhost is not permitted as a forwarding target.

The separate built-in echo gateway is rate-limited using the policies of the application that owns the key:

```cmd
curl.exe -i -H "X-API-Key: PASTE_YOUR_KEY" http://localhost:8081/api/gateway/demo/weather
```

Allowed requests receive an echo response; excess requests return HTTP 429 and `Retry-After`. Quota headers report the evaluated policy's limit, remaining capacity and reset time (Unix seconds). If storage is unavailable, checks fail closed with HTTP 503. When multiple policies apply they run in ascending ID order; earlier policies can consume quota even when a later policy rejects the request.

### Forward to an upstream

Set the application's base target URL to a public HTTP(S) hostname, for example `https://api.example.com/v1`, then send a request using a key belonging to that application:

```cmd
curl.exe -i -H "X-API-Key: PASTE_YOUR_KEY" "http://localhost:8081/api/gateway/proxy/weather?units=metric"
```

After authentication, IP-ban and policy checks, this forwards to `https://api.example.com/v1/weather?units=metric`; rejected requests never reach the upstream. GET, POST, PUT, PATCH and DELETE are supported. The upstream status, body and content type are returned along with rate-limit headers. Requests and responses are limited to 1 MiB. Only `Accept` and `Content-Type` request headers are forwarded; API keys, authorization and cookies are not. Redirects are returned without being followed or forwarding their `Location` header. Connection and idle-read timeouts are five seconds; connection or response failures return 502.

For safety, targets must use public DNS hostnames and resolve to public IPv4 addresses; local/private addresses, IP literals and IPv6-only targets are not supported. The actual connection uses a filtered DNS resolution, and redirects are not followed. Paths containing traversal or encoded path separators are rejected. This is a basic gateway, not a general-purpose transparent proxy; it does not support upstream authentication, streaming, arbitrary headers or WebSockets.

The entry point is `src/main.tsx`; the dashboard and its sections are in
`src/components/`. The stylesheet is `src/style.css`, and `src/vite-env.d.ts`
provides TypeScript's declarations for Vite imports. Format the frontend source
with `npx prettier --write src`.

## Backend limitations and security

This is not production-ready. JWT signing requires a Base64-encoded random key of at least 64 bytes in `APP_JWT_SECRET`; configure it from a secret manager, keep it stable across restarts, and rotate it if compromised. Existing tokens are invalidated when it changes. Use HTTPS and a same-origin `/api` reverse proxy where possible. Cross-origin browser access is denied by default; if necessary, set `APP_CORS_ALLOWED_ORIGINS` to a comma-separated list of exact origins, for example `https://console.example.com,https://admin.example.com` (no paths, trailing slashes or wildcards). CORS is not authentication and does not restrict non-browser clients.

Enforcement is synchronized within one backend process only: do not run multiple instances against the same database. File-backed H2 requires a persistent, writable disk and backups; ephemeral hosting storage will lose data. Additional deployment hardening is needed, including trusted client-IP handling behind proxies and protection against abusive login and registration traffic. Do not expose this prototype to untrusted users without a security review. Copy a newly generated API key before leaving the keys panel; the raw secret is shown only once. New secrets are stored as salted hashes; previously issued SHA-256 keys remain valid until revoked and should be replaced. The playground checks limits rather than forwarding requests. Telemetry is recorded per evaluated policy rather than once per request. Sliding window applies the configured limit over the configured period. Token and leaky buckets allow an initial burst of that limit and replenish capacity at limit/window; leaky bucket drops excess rather than queuing it.

Policies can optionally wait up to 1–2000 ms for quota before returning 429. The total waiting time per request is capped at two seconds and at most 64 requests per backend instance may wait concurrently; other requests are rejected immediately. A successful delayed policy check is recorded as `THROTTLED`. Earlier policies can consume quota even when a later policy rejects.

Policy scopes share quota per API key, client IP, endpoint path or across the whole application. The optional endpoint filter accepts an exact path such as `/weather` or a prefix such as `/v1/**` (matching `/v1` and its children); blank matches every path. The endpoint scope counts separately per actual path. By default the client IP is the direct peer address; see the [root README](../README.md#vercel-and-render-demo-configuration) for the opt-in Vercel proxy mode.

The playground can send 1–25 sequential requests and displays each response's status, body and quota headers. A `429` does not stop the burst; other errors stop it and are displayed.

## Temporary IP bans

Enable IP blocking in a policy to block the client IP for the chosen duration (1–86400 seconds) after three rejected requests under that policy within its window, counted from the first rejection. Successful delayed requests are not violations. Blocks apply to the application, including its other keys and paths; they expire automatically and blocked requests return 429 with `Retry-After` and `IP_BLOCKED` telemetry. Requests already in flight may finish while a ban is being created. In Policies, select an application and use **Manage an IP address** to check, block or unblock a numeric IPv4/IPv6 address. Manual unblocking does not clear pending violation counts for other policies, which may trigger a new block.

By default only the direct peer address is used; behind a proxy this can ban all users sharing that proxy. An opt-in Vercel mode is described in the [root README](../README.md#vercel-and-render-demo-configuration); verify the deployed trust chain before enabling IP bans. The owner-authenticated management endpoints are `GET` and `DELETE /api/applications/{id}/ip-ban?ip=...`, and `POST /api/applications/{id}/ip-ban` with `{"ip":"127.0.0.1","durationSeconds":300}`. Storage failures fail closed with 503.
