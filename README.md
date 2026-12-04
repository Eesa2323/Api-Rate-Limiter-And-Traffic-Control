# API Rate Limiter and Traffic Management

A Spring Boot and React API traffic-management platform for configuring rate limits, testing requests and inspecting recorded traffic. Applications can use API keys, throttling, temporary IP bans and a basic gateway that forwards allowed requests to a public upstream.

## Features

- **Workspaces:** Register and sign in, or start in an isolated guest workspace that expires after 24 hours.
- **Applications and API keys:** Organize services, create and revoke keys, and copy new key secrets when they are shown.
- **Rate-limit policies:** Choose token bucket, leaky bucket or sliding window; set a limit and window; and scope quota by API key, IP address, endpoint or application.
- **Traffic controls:** Filter policies by exact path or path prefix, optionally wait for capacity, or temporarily ban an IP after repeated rejections. Owners can also manage bans manually.
- **Gateway:** Send requests to a protected built-in echo or forward allowed requests to a configured public HTTP(S) upstream.
- **Telemetry and playground:** View recorded outcomes, inspect separately labelled sample telemetry, and send a burst of test requests.
- **Local persistence:** File-backed H2 stores accounts, applications, telemetry and unexpired rate-limit and ban state across normal restarts. Redis and Docker are not required.

## Technology

- Java 17, Spring Boot, Spring Security and Spring Data JPA
- H2 file database and database-backed rate-limit state
- React, TypeScript and Vite
- Maven wrapper, JUnit and Vitest

## Getting started

### Prerequisites

- Java 17
- Node.js and npm
- Internet access for the Maven wrapper and npm dependencies on first setup

The following commands use PowerShell on Windows and start from the project root.

### 1. Configure the signing secret

The backend requires `APP_JWT_SECRET` to be a Base64-encoded random key of at least 64 bytes:

```powershell
$bytes = New-Object byte[] 64
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
$env:APP_JWT_SECRET = [Convert]::ToBase64String($bytes)
```

This sets the secret only in the current terminal. Store it securely outside the repository and reuse it across restarts if existing tokens must remain valid. Changing the secret invalidates existing tokens; never commit it.

### 2. Start the backend

In the same terminal:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
```

The backend normally defaults to port `8080`. The command above uses `8081` to match the frontend development proxy.

### 3. Start the frontend

In another terminal, from the project root:

```powershell
Set-Location frontend
npm install
npm run dev
```

Open the local URL printed by Vite. To use a different backend port, set `$env:VITE_BACKEND_URL = "http://localhost:8080"` in the frontend terminal before starting Vite.

### 4. Try the example

1. The dashboard starts in a guest workspace with its own Example API, key and policy.
2. Open **Playground**, where the example key is prefilled when available, and send requests to `/weather`.
3. Use a request count of 8 to try the example policy: five requests per minute and a 15-second IP ban after three rejections. Existing traffic or bans can affect the outcome.
4. Open **Overview** or **Telemetry** to inspect recorded events. Sample telemetry is labelled separately and is not included in real totals.
5. Use **Sign up** or **Sign in** for a separate account workspace. Guest data is not transferred.

The example secret is kept in the current browser tab's session storage. If it is lost, generate a new key and revoke the old one.

You can also create your own application. Leave its base target URL blank to use the built-in test gateway, or set it to `https://jsonplaceholder.typicode.com` to try forwarding a request to `/posts/1`. The Playground simulates checks and does not forward requests.

## Gateway examples

Create a key in the dashboard and copy its secret. With the backend on port `8081`, test the protected echo:

```powershell
curl.exe -i -H "X-API-Key: YOUR_KEY" "http://localhost:8081/api/gateway/demo/weather"
```

The echo checks the key's application policies and returns quota headers. A rejected request returns HTTP 429 with `Retry-After`. The separate `GET /api/demo/weather` endpoint is an **unprotected** sample and does not apply rate limits.

To forward requests, configure the application's base target URL, for example `https://api.example.com/v1`, then send:

```powershell
curl.exe -i -H "X-API-Key: YOUR_KEY" "http://localhost:8081/api/gateway/proxy/weather?units=metric"
```

If allowed, the gateway forwards to `https://api.example.com/v1/weather?units=metric`. The playground simulates checks and does not forward traffic. The gateway supports GET, POST, PUT, PATCH and DELETE, with request and response bodies limited to 1 MiB. It forwards only `Accept` and `Content-Type` request headers, does not follow redirects, and does not support upstream authentication, streaming or WebSockets.

Targets must be public HTTP(S) hostnames resolving to public IPv4 addresses. Local and private addresses, IP literals and IPv6-only targets are not supported. See the [frontend README](frontend/README.md) for more details.

## API overview

Management endpoints use a bearer token; playground and gateway checks use `X-API-Key`.

| Purpose | Endpoint |
| --- | --- |
| Register, sign in, or create a guest session | `POST /api/auth/register`, `/api/auth/login`, `/api/auth/guest` |
| Set up the example workspace | `POST /api/demo/setup` |
| Manage applications | `/api/applications` |
| Manage an application's keys | `/api/applications/{appId}/keys` |
| Manage an application's policies | `/api/applications/{appId}/policies` |
| Check, create or remove an IP ban | `/api/applications/{appId}/ip-ban` |
| Query recorded events | `GET /api/analytics/recent`, `GET /api/analytics/ip/{ip}` |
| Simulate a rate-limit check | `POST /api/playground/request` |
| Protected echo and forwarding | `/api/gateway/demo/**`, `/api/gateway/proxy/**` |

## Storage and deployment

The default database is `data/rate-limiter.mv.db` relative to the backend's working directory. Start from the same directory each time, use persistent writable storage, and back up the database safely with the backend stopped. Guest accounts and their data expire after 24 hours and are removed by an hourly cleanup job. Guest creation is limited to five per direct IP per hour.

Docker is optional. With Docker Compose installed and `APP_JWT_SECRET` set, run `docker compose up --build` from the project root to start the backend on port `8080` with a persistent volume. The frontend runs separately; configure its proxy target accordingly.

## Deployment and security

- This is a **single-instance prototype**, not a distributed limiter. Do not run multiple backend instances against the same database.
- Use a stable signing secret from a secret manager, HTTPS and a same-origin `/api` reverse proxy. Vite's proxy is for development only.
- Cross-origin browser access is denied by default. If needed, set `APP_CORS_ALLOWED_ORIGINS` to comma-separated exact origins, such as `https://console.example.com,https://admin.example.com`, without paths, trailing slashes or wildcards. CORS is not authentication.
- Browser authentication tokens are stored in local storage and are accessible to scripts on the page. New API key secrets are shown once and stored as salted hashes.
- IP limits and bans use the direct peer address by default. An opt-in Vercel proxy mode is available below, but its deployed header behavior must be verified before relying on IP-based controls.
- Login and registration require additional abuse protection. Review the security and deployment setup before exposing the app to untrusted users.
- Events are recorded per evaluated policy, not necessarily once per request. Policies run in ascending ID order; earlier policies can consume quota even when a later one rejects.
- Token and leaky buckets allow an initial burst and refill at the configured rate; the leaky bucket drops excess rather than queuing it. Throttling waits up to the configured delay, subject to a two-second total request deadline and a limit on concurrent waiters.

### Vercel and Render demo configuration

The included `frontend/vercel.json` routes `/api/` requests to Render and adds an origin secret. On Vercel, set the project root to `frontend` and configure these environment variables for the intended deployment environment:

| Variable | Value |
| --- | --- |
| `RENDER_BACKEND_URL` | Your Render HTTPS origin, for example `https://your-service.onrender.com`, without a trailing slash |
| `ORIGIN_SECRET` | The random origin secret described below; keep it server-side and never prefix it with `VITE_` |

On Render, configure the same backend with:

| Variable | Value |
| --- | --- |
| `APP_CLIENT_IP_MODE` | `vercel` |
| `APP_VERCEL_ORIGIN_SECRET` | Exactly the same value as Vercel's `ORIGIN_SECRET` |
| `APP_JWT_SECRET` | A separate Base64 signing key, as described above |
| `SERVER_PORT` | `10000` |
| `APP_CORS_ALLOWED_ORIGINS` | Your exact Vercel site origin, without a trailing slash |

Generate the origin secret separately from the JWT key in PowerShell:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
[Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
```

Save the output in both providers' secret settings, never in the repository. In Vercel mode, the backend rejects API requests without the matching secret and accepts a single validated `X-Vercel-Forwarded-For` address. Direct requests to the Render API are therefore rejected; use the Vercel URL for gateway requests. Local development defaults to `direct` mode and ignores forwarded IP headers.

**Before inviting testers**, verify the deployed Vercel-to-Render route: confirm separate visitor IPs are recorded separately, forged client-supplied forwarding headers cannot change them, and direct Render requests with missing or wrong secrets are rejected. Header behavior and provider configuration cannot be established by local tests. Do not rely on IP controls until these checks pass. Avoid logging or exposing the origin secret, and rotate it in both services if compromised.

On a free Render web service, the local H2 database is lost on spin-down, restart or redeploy; accounts, telemetry and limiter state are temporary. The service can also take time to wake up. This proxy configuration does not add persistent storage or make the application production-ready.

## Tests

From the project root:

```powershell
.\mvnw.cmd test
```

For frontend tests and a production build:

```powershell
Set-Location frontend
npm test
npm run build
```

## Project structure

```text
src/main/java/com/example/ratelimiter/
  config/        Security configuration
  controller/    REST endpoints and gateways
  dto/           API request and response types
  entity/        Persistent domain models
  repository/    Database access
  security/      JWT authentication
  service/       Workspace and application services
  service/ratelimit/  Rate-limit state, bans and forwarding
src/test/        Backend tests
frontend/src/    React dashboard, styles and frontend tests
```

Developed by Eesa Munir.
