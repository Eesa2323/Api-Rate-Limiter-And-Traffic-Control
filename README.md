# Rate Limiter Java - API Rate Limiting & Traffic Management Platform

> **Development prototype:** This README contains older, unverified claims and API examples. See the [frontend README](frontend/README.md) for current setup and limitations. The app now uses file-backed H2 and does not require Redis or Docker. Run only one backend instance per database; rate limiting is not distributed. The app is not production-ready.

A comprehensive Spring Boot application for managing API rate limiting, traffic control, and analytics. Features multiple rate-limiting algorithms, JWT authentication, and a REST API for policy management.

## 🚀 Features

### Authentication & Security
- **JWT-based Authentication**: Secure token generation and validation
- **User Registration & Login**: Create user accounts and authenticate
- **Password Encryption**: BCrypt hashing for password security
- **CORS Support**: Cross-origin access is denied by default and can be allowlisted
- **Stateless Session Management**: JWT tokens for scalable authentication

### Rate Limiting Algorithms
- **Token Bucket**: Smooth rate limiting with token replenishment
- **Leaky Bucket**: FIFO queue-based rate limiting
- **Sliding Window**: Time-window based request counting
- **Sliding Window Log**: Precise request timestamp tracking

### API Management
- **Applications Management**: Create and manage API applications
- **API Keys**: Generate and manage API keys for applications
- **Rate Limit Policies**: Define custom rate-limiting policies per API key
- **Policy Templates**: Pre-configured policies for common use cases

### Analytics & Monitoring
- **Request Telemetry**: Track all API requests and rate-limit events
- **Analytics Endpoints**: Query usage statistics and trends
- **Real-time Monitoring**: Monitor active policies and enforcement

### Playground
- **API Testing**: Test rate-limiting algorithms in real-time
- **Algorithm Comparison**: Compare different rate-limiting strategies
- **Policy Simulation**: Simulate policies before deployment

## 🛠️ Technology Stack

- **Framework**: Spring Boot 4.2.0
- **Language**: Java 17
- **Database**: File-backed H2 (single-server development)
- **Authentication**: JWT (jjwt 0.12.3)
- **ORM**: Hibernate / JPA
- **Build Tool**: Maven 3.10.2
- **Testing**: JUnit 5, Spring Test
- **Server**: Apache Tomcat 11

## 📋 Project Structure

```
src/main/java/com/example/ratelimiter/
├── entity/                 # JPA Entity classes
│   ├── User
│   ├── Application
│   ├── ApiKey
│   ├── RateLimitPolicy
│   └── RequestTelemetry
├── dto/                    # Data Transfer Objects
│   ├── AuthRequest/Response
│   ├── ApplicationDTO
│   ├── ApiKeyDTO
│   ├── PolicyDTO
│   └── TelemetryDTO
├── repository/             # JPA Repository interfaces
│   ├── UserRepository
│   ├── ApplicationRepository
│   ├── ApiKeyRepository
│   ├── RateLimitPolicyRepository
│   └── RequestTelemetryRepository
├── service/                # Business Logic Layer
│   ├── AuthService
│   ├── ApplicationService
│   ├── ApiKeyService
│   ├── RateLimitPolicyService
│   └── RateLimitEnforcementService
├── service/ratelimit/      # Database-backed checks and IP bans
│   ├── DatabaseRateLimitStore
│   └── IpBanService
├── controller/             # REST Endpoints
│   ├── AuthController
│   ├── ApplicationController
│   ├── ApiKeyController
│   ├── PolicyController
│   ├── AnalyticsController
│   └── PlaygroundController
├── security/               # Security Configuration
│   ├── JwtTokenProvider
│   ├── JwtAuthenticationFilter
│   └── CustomUserDetails
├── config/                 # Application Configuration
│   ├── SecurityConfig
│   └── CorsConfig
└── util/                   # Utility Classes
    └── RateLimitingUtil

src/main/resources/
├── application.properties  # Application configuration
└── db/migration/           # Database migrations (optional)

docker-compose.yml         # Optional backend container and data volume
Dockerfile                 # Application containerization
```

## 🚦 Getting Started

### Prerequisites
- Java 17 or higher
- Maven 3.6+
- Node.js and npm for the frontend

### Installation

1. **Clone the repository**
   ```bash
   cd rate-limiter-java
   ```

2. **Build the project**
   ```bash
   ./mvnw clean package -DskipTests
   ```

3. **Run the application**
   Set `APP_JWT_SECRET` first; see the [frontend README](frontend/README.md) for key generation, persistent storage, CORS and deployment limitations.
   ```bash
   java -jar target/rate-limiter-0.0.1-SNAPSHOT.jar
   ```

   The application will start on `http://localhost:8080`

### Docker Setup

Docker is optional. To run the backend in Docker Compose:

```bash
docker-compose up -d
```

This starts the Spring Boot backend at http://localhost:8080 with a persistent Docker volume. The frontend is started separately.

## 📡 API Endpoints

### Authentication

#### Register User
```bash
POST /api/auth/register
Content-Type: application/json

{
  "email": "user@example.com",
  "password": "securePassword123"
}

Response (201):
{
  "token": "eyJhbGc...",
  "type": "Bearer",
  "expiresIn": 86400000
}
```

#### Login
```bash
POST /api/auth/login
Content-Type: application/json

{
  "email": "user@example.com",
  "password": "securePassword123"
}

Response (200):
{
  "token": "eyJhbGc...",
  "type": "Bearer",
  "expiresIn": 86400000
}
```

### Applications

#### Create Application
```bash
POST /api/applications
Authorization: Bearer <token>
Content-Type: application/json

{
  "name": "My API",
  "description": "My API service"
}

Response (201):
{
  "id": 1,
  "name": "My API",
  "description": "My API service",
  "createdAt": "2026-12-02T23:00:00Z"
}
```

#### Get All Applications
```bash
GET /api/applications
Authorization: Bearer <token>

Response (200):
[
  {
    "id": 1,
    "name": "My API",
    "description": "My API service",
    "createdAt": "2026-12-02T23:00:00Z"
  }
]
```

### API Keys

#### Generate API Key
```bash
POST /api/keys
Authorization: Bearer <token>
Content-Type: application/json

{
  "applicationId": 1,
  "name": "Production Key"
}

Response (201):
{
  "id": 1,
  "key": "sk_live_xxxxxxxxxxxx",
  "name": "Production Key",
  "applicationId": 1,
  "createdAt": "2026-12-02T23:00:00Z",
  "lastUsed": null
}
```

#### List API Keys
```bash
GET /api/keys?applicationId=1
Authorization: Bearer <token>

Response (200):
[
  {
    "id": 1,
    "key": "sk_live_xxxxxxxxxxxx",
    "name": "Production Key",
    "applicationId": 1,
    "createdAt": "2026-12-02T23:00:00Z",
    "lastUsed": "2026-12-02T23:05:00Z"
  }
]
```

### Rate Limit Policies

#### Create Policy
```bash
POST /api/policies
Authorization: Bearer <token>
Content-Type: application/json

{
  "apiKeyId": 1,
  "name": "Standard Rate Limit",
  "algorithm": "TOKEN_BUCKET",
  "maxRequests": 100,
  "windowDurationSeconds": 60,
  "enabled": true
}

Response (201):
{
  "id": 1,
  "apiKeyId": 1,
  "name": "Standard Rate Limit",
  "algorithm": "TOKEN_BUCKET",
  "maxRequests": 100,
  "windowDurationSeconds": 60,
  "enabled": true,
  "createdAt": "2026-12-02T23:00:00Z"
}
```

#### Update Policy
```bash
PUT /api/policies/1
Authorization: Bearer <token>
Content-Type: application/json

{
  "name": "Updated Policy",
  "maxRequests": 200,
  "enabled": true
}

Response (200):
{
  "id": 1,
  "apiKeyId": 1,
  "name": "Updated Policy",
  "algorithm": "TOKEN_BUCKET",
  "maxRequests": 200,
  "windowDurationSeconds": 60,
  "enabled": true,
  "createdAt": "2026-12-02T23:00:00Z"
}
```

### Analytics

#### Get Usage Statistics
```bash
GET /api/analytics/usage?applicationId=1&startDate=2026-12-01&endDate=2026-12-03
Authorization: Bearer <token>

Response (200):
{
  "applicationId": 1,
  "totalRequests": 5234,
  "blockedRequests": 123,
  "allowedRequests": 5111,
  "startDate": "2026-12-01",
  "endDate": "2026-12-03"
}
```

#### Get Request Telemetry
```bash
GET /api/analytics/telemetry?apiKeyId=1&limit=100
Authorization: Bearer <token>

Response (200):
[
  {
    "id": 1,
    "apiKeyId": 1,
    "policyId": 1,
    "timestamp": "2026-12-02T23:05:00Z",
    "requestPath": "/api/users",
    "requestMethod": "GET",
    "statusCode": 200,
    "allowed": true,
    "tokensConsumed": 1
  }
]
```

### Playground

#### Test Algorithm
```bash
POST /api/playground/test
Content-Type: application/json

{
  "algorithm": "TOKEN_BUCKET",
  "maxRequests": 100,
  "windowDurationSeconds": 60,
  "simulatedRequests": 150
}

Response (200):
{
  "algorithm": "TOKEN_BUCKET",
  "totalRequests": 150,
  "allowedRequests": 100,
  "blockedRequests": 50,
  "allowedPercentage": 66.67
}
```

## ⚙️ Configuration

### Environment Variables

Create a `.env` file or set these environment variables:

```properties
# Server
SERVER_PORT=8080
SERVER_SERVLET_CONTEXT_PATH=/

# Database
SPRING_DATASOURCE_URL=jdbc:h2:file:./data/rate-limiter
SPRING_DATASOURCE_USERNAME=sa
SPRING_DATASOURCE_PASSWORD=

# JWT
# Set APP_JWT_SECRET from your secret manager (Base64-encoded 64+ random bytes).
# Optional: APP_CORS_ALLOWED_ORIGINS=https://console.example.com
APP_JWT_EXPIRATION=86400000

# Logging
LOGGING_LEVEL_ROOT=INFO
LOGGING_LEVEL_COM_EXAMPLE_RATELIMITER=DEBUG
```

### Production Configuration

The single-server development configuration is not production-ready. PostgreSQL alone does not make enforcement distributed:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/ratelimiter
spring.datasource.username=postgres
spring.datasource.password=your_password
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect
```

## 🧪 Testing

Run the test suite:

```bash
./mvnw test
```

Run with coverage:

```bash
./mvnw jacoco:report
```

Coverage report: `target/site/jacoco/index.html`

## 📊 Rate Limiting Algorithms

### Token Bucket
- **Best For**: Burst traffic handling
- **Features**: Smooth refill rate, allows controlled bursts
- **Config**: `maxRequests`, `windowDurationSeconds`

### Leaky Bucket
- **Best For**: Constant-rate limiting
- **Features**: FIFO queue, steady output rate
- **Config**: `maxRequests`, `windowDurationSeconds`

### Sliding Window
- **Best For**: Simple time-window based limiting
- **Features**: Counter-based, low memory overhead
- **Config**: `maxRequests`, `windowDurationSeconds`

### Sliding Window Log
- **Best For**: Precise request tracking
- **Features**: Maintains timestamp log, most accurate
- **Config**: `maxRequests`, `windowDurationSeconds`

## 🔒 Security

- **JWT Tokens**: 24-hour expiration (configurable)
- **Password Hashing**: BCrypt with salt
- **CORS**: Explicit origin allowlist, empty by default
- **CSRF Protection**: Enabled by default
- **Rate Limiting**: Built-in protection against abuse

## 📈 Performance Considerations

- **Persistent state**: Limits and bans are stored in the database
- **Connection Pooling**: HikariCP for database connections
- **Single backend instance**: Enforcement is serialized within one process
- **Efficient Algorithms**: O(1) or O(log n) operations

## 🐛 Troubleshooting

### Port 8080 Already in Use
```bash
# Windows
netstat -ano | findstr :8080

# Linux/Mac
lsof -i :8080
```

### Database Connection Issues
Check `application.properties` for correct connection string and credentials.

### Storage Errors
Check that the backend can write to its data directory and that no other process is using the database.

## 📝 Database Schema

### Users Table
```sql
CREATE TABLE users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  email VARCHAR(255) UNIQUE NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### Applications Table
```sql
CREATE TABLE applications (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  name VARCHAR(255) NOT NULL,
  description TEXT,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id)
);
```

### API Keys Table
```sql
CREATE TABLE api_keys (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  application_id BIGINT NOT NULL,
  key_hash VARCHAR(255) UNIQUE NOT NULL,
  name VARCHAR(255),
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  last_used_at TIMESTAMP,
  FOREIGN KEY (application_id) REFERENCES applications(id)
);
```

### Rate Limit Policies Table
```sql
CREATE TABLE rate_limit_policies (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  api_key_id BIGINT NOT NULL,
  name VARCHAR(255) NOT NULL,
  algorithm VARCHAR(50),
  max_requests INT,
  window_duration_seconds INT,
  enabled BOOLEAN DEFAULT true,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (api_key_id) REFERENCES api_keys(id)
);
```

### Request Telemetry Table
```sql
CREATE TABLE request_telemetry (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  api_key_id BIGINT NOT NULL,
  policy_id BIGINT,
  timestamp TIMESTAMP,
  request_path VARCHAR(2048),
  request_method VARCHAR(10),
  status_code INT,
  allowed BOOLEAN,
  tokens_consumed INT,
  FOREIGN KEY (api_key_id) REFERENCES api_keys(id),
  FOREIGN KEY (policy_id) REFERENCES rate_limit_policies(id)
);
```

## 📚 Additional Resources

- [Spring Boot Documentation](https://spring.io/projects/spring-boot)
- [JWT Best Practices](https://tools.ietf.org/html/rfc8949)
- [Rate Limiting Algorithms](https://en.wikipedia.org/wiki/Token_bucket)

## 📄 License

This project is provided as-is for educational and production use.

## 👨‍💻 Development

Built with Spring Boot 4.2.0, Java 17, and Maven. Current enforcement supports one backend instance.

---

**Last Updated**: 2026-12-02  
**Current Version**: 0.0.1-SNAPSHOT  
**Status**: Running ✅
