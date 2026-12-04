# Quick Start Guide - Rate Limiter Java API

Get the Rate Limiter API running in 5 minutes!

## Prerequisites
- Java 17+ installed
- Maven 3.6+ installed (or use the bundled `./mvnw` command)

## 🚀 Quick Start (5 minutes)

### 1. Build the Project
```bash
cd rate-limiter-java
./mvnw clean package -DskipTests
```
This creates a JAR file at `target/rate-limiter-0.0.1-SNAPSHOT.jar`

### 2. Run the Application
```bash
java -jar target/rate-limiter-0.0.1-SNAPSHOT.jar
```

You should see:
```
Tomcat started on port 8080 (http) with context path '/'
Started RateLimiterApplication in X.XXX seconds
```

✅ The API is now running at http://localhost:8080

## 📌 First Steps

### Step 1: Register a User
```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "user@example.com",
    "password": "password123"
  }'
```

**Response:**
```json
{
  "token": "eyJhbGciOiJIUzUxMiJ9...",
  "type": "Bearer",
  "expiresIn": 86400000
}
```

👉 **Save the token!** You'll need it for the next steps.

### Step 2: Create an Application
```bash
curl -X POST http://localhost:8080/api/applications \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "My First API",
    "description": "My test API application"
  }'
```

**Response:**
```json
{
  "id": 1,
  "name": "My First API",
  "description": "My test API application",
  "createdAt": "2026-12-02T23:00:00Z"
}
```

### Step 3: Generate an API Key
```bash
curl -X POST http://localhost:8080/api/keys \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "applicationId": 1,
    "name": "Development Key"
  }'
```

**Response:**
```json
{
  "id": 1,
  "key": "sk_live_xxxxxxxxxxxx",
  "name": "Development Key",
  "applicationId": 1,
  "createdAt": "2026-12-02T23:00:00Z",
  "lastUsed": null
}
```

👉 **Save the API key!** This is what you'll use to make rate-limited API calls.

### Step 4: Create a Rate Limit Policy
```bash
curl -X POST http://localhost:8080/api/policies \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "apiKeyId": 1,
    "name": "100 requests per minute",
    "algorithm": "TOKEN_BUCKET",
    "maxRequests": 100,
    "windowDurationSeconds": 60,
    "enabled": true
  }'
```

**Response:**
```json
{
  "id": 1,
  "apiKeyId": 1,
  "name": "100 requests per minute",
  "algorithm": "TOKEN_BUCKET",
  "maxRequests": 100,
  "windowDurationSeconds": 60,
  "enabled": true,
  "createdAt": "2026-12-02T23:00:00Z"
}
```

### Step 5: Check Your Applications
```bash
curl http://localhost:8080/api/applications \
  -H "Authorization: Bearer YOUR_TOKEN_HERE"
```

**Response:**
```json
[
  {
    "id": 1,
    "name": "My First API",
    "description": "My test API application",
    "createdAt": "2026-12-02T23:00:00Z"
  }
]
```

## 🧪 Test the Rate Limiter

Use the Playground endpoint to test algorithms:

```bash
curl -X POST http://localhost:8080/api/playground/test \
  -H "Content-Type: application/json" \
  -d '{
    "algorithm": "TOKEN_BUCKET",
    "maxRequests": 100,
    "windowDurationSeconds": 60,
    "simulatedRequests": 150
  }'
```

**Response:** Shows that 100 requests passed and 50 were blocked.

## 🔑 Rate Limiting Algorithms

Choose the best algorithm for your use case:

| Algorithm | Use Case | Config |
|-----------|----------|--------|
| **TOKEN_BUCKET** | Burst traffic, smooth limiting | `maxRequests`, `windowDurationSeconds` |
| **LEAKY_BUCKET** | Constant rate, queue-based | `maxRequests`, `windowDurationSeconds` |
| **SLIDING_WINDOW** | Simple time-window based | `maxRequests`, `windowDurationSeconds` |
| **SLIDING_WINDOW_LOG** | Precise tracking with timestamps | `maxRequests`, `windowDurationSeconds` |

## 📊 Get Analytics

View usage statistics:

```bash
curl "http://localhost:8080/api/analytics/usage?applicationId=1" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE"
```

## 🛑 Stop the Application

Press `Ctrl + C` in the terminal where the app is running.

## ⚙️ Configuration

The app uses H2 (in-memory database) by default for quick testing.

**To use PostgreSQL:**
1. Install PostgreSQL
2. Update `src/main/resources/application.properties`:
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/ratelimiter
spring.datasource.username=postgres
spring.datasource.password=your_password
```

3. Rebuild and run:
```bash
./mvnw clean package -DskipTests
java -jar target/rate-limiter-0.0.1-SNAPSHOT.jar
```

## 🐛 Troubleshooting

### "Port 8080 is already in use"
```bash
# Windows
netstat -ano | findstr :8080
taskkill /PID <PID> /F

# Linux/Mac
lsof -i :8080
kill -9 <PID>
```

### "Invalid token" error
Make sure you:
1. Got a valid token from `/api/auth/register` or `/api/auth/login`
2. Include it in the `Authorization: Bearer` header
3. Tokens expire after 24 hours by default

### "Application not found" error
Make sure the `applicationId` matches what you created in Step 2.

## 📚 Full Documentation

See [README.md](README.md) for complete API documentation and advanced features.

## 🎯 Next Steps

1. ✅ Explore all endpoints in the [README.md](README.md)
2. ✅ Create multiple API keys for different environments
3. ✅ Set up different rate-limiting policies
4. ✅ Monitor usage with analytics endpoints
5. ✅ Deploy with Docker (see docker-compose.yml)

## 💡 Tips

- **Tokens expire after 24 hours** – You'll need to login again
- **API Keys are secret** – Treat them like passwords
- **Test policies** in the Playground before deploying
- **Monitor usage** regularly to adjust rate limits
- **Use different policies** for different client types

---

Happy Rate Limiting! 🎉
