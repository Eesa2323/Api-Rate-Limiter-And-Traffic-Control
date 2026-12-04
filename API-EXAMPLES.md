# API Examples & Testing Guide

This document provides ready-to-use cURL examples for all API endpoints.

## Table of Contents
1. [Authentication](#authentication)
2. [Applications](#applications)
3. [API Keys](#api-keys)
4. [Rate Limit Policies](#rate-limit-policies)
5. [Analytics](#analytics)
6. [Playground](#playground)

## Authentication

### Register a New User

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john@example.com",
    "password": "securePassword123"
  }'
```

**Response (201 Created):**
```json
{
  "token": "eyJhbGciOiJIUzUxMiJ9.eyJ1c2VySWQiOjEsImVtYWlsIjoiam9obkBleGFtcGxlLmNvbSIsInN1YiI6ImpvaG5AZXhhbXBsZS5jb20iLCJpYXQiOjE2OTg5MTAwMDAsImV4cCI6MTY5ODk5NjQwMH0.xxxxx",
  "type": "Bearer",
  "expiresIn": 86400000
}
```

**Store the token for use in other requests:**
```bash
export TOKEN="eyJhbGciOiJIUzUxMiJ9.eyJ1c2VySWQiOjEsImVtYWlsIjoiam9obkBleGFtcGxlLmNvbSIsInN1YiI6ImpvaG5AZXhhbXBsZS5jb20iLCJpYXQiOjE2OTg5MTAwMDAsImV4cCI6MTY5ODk5NjQwMH0.xxxxx"
```

### Login

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john@example.com",
    "password": "securePassword123"
  }'
```

**Response (200 OK):**
```json
{
  "token": "eyJhbGciOiJIUzUxMiJ9...",
  "type": "Bearer",
  "expiresIn": 86400000
}
```

## Applications

### Create Application

```bash
curl -X POST http://localhost:8080/api/applications \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Mobile App API",
    "description": "Backend API for mobile application"
  }'
```

**Response (201 Created):**
```json
{
  "id": 1,
  "name": "Mobile App API",
  "description": "Backend API for mobile application",
  "createdAt": "2026-12-02T23:00:00Z"
}
```

### Get All Applications

```bash
curl http://localhost:8080/api/applications \
  -H "Authorization: Bearer $TOKEN"
```

**Response (200 OK):**
```json
[
  {
    "id": 1,
    "name": "Mobile App API",
    "description": "Backend API for mobile application",
    "createdAt": "2026-12-02T23:00:00Z"
  },
  {
    "id": 2,
    "name": "Web App API",
    "description": "Backend API for web application",
    "createdAt": "2026-12-02T23:05:00Z"
  }
]
```

### Get Single Application

```bash
curl http://localhost:8080/api/applications/1 \
  -H "Authorization: Bearer $TOKEN"
```

**Response (200 OK):**
```json
{
  "id": 1,
  "name": "Mobile App API",
  "description": "Backend API for mobile application",
  "createdAt": "2026-12-02T23:00:00Z"
}
```

### Delete Application

```bash
curl -X DELETE http://localhost:8080/api/applications/1 \
  -H "Authorization: Bearer $TOKEN"
```

**Response (204 No Content)** - No body returned

## API Keys

### Generate API Key

```bash
curl -X POST http://localhost:8080/api/keys \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "applicationId": 1,
    "name": "Production Key"
  }'
```

**Response (201 Created):**
```json
{
  "id": 1,
  "key": "sk_live_a1b2c3d4e5f6g7h8i9j0",
  "name": "Production Key",
  "applicationId": 1,
  "createdAt": "2026-12-02T23:00:00Z",
  "lastUsed": null
}
```

### List API Keys

```bash
curl "http://localhost:8080/api/keys?applicationId=1" \
  -H "Authorization: Bearer $TOKEN"
```

**Response (200 OK):**
```json
[
  {
    "id": 1,
    "key": "sk_live_a1b2c3d4e5f6g7h8i9j0",
    "name": "Production Key",
    "applicationId": 1,
    "createdAt": "2026-12-02T23:00:00Z",
    "lastUsed": "2026-12-02T23:30:00Z"
  },
  {
    "id": 2,
    "key": "sk_test_x1y2z3a4b5c6d7e8f9g0",
    "name": "Testing Key",
    "applicationId": 1,
    "createdAt": "2026-12-02T23:05:00Z",
    "lastUsed": null
  }
]
```

### Delete API Key

```bash
curl -X DELETE http://localhost:8080/api/keys/1 \
  -H "Authorization: Bearer $TOKEN"
```

**Response (204 No Content)** - No body returned

## Rate Limit Policies

### Create Policy

```bash
curl -X POST http://localhost:8080/api/policies \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "apiKeyId": 1,
    "name": "Standard Rate Limit",
    "algorithm": "TOKEN_BUCKET",
    "maxRequests": 100,
    "windowDurationSeconds": 60,
    "enabled": true
  }'
```

**Response (201 Created):**
```json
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

### Get All Policies

```bash
curl "http://localhost:8080/api/policies?apiKeyId=1" \
  -H "Authorization: Bearer $TOKEN"
```

**Response (200 OK):**
```json
[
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
]
```

### Update Policy

```bash
curl -X PUT http://localhost:8080/api/policies/1 \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Premium Rate Limit",
    "maxRequests": 1000,
    "enabled": true
  }'
```

**Response (200 OK):**
```json
{
  "id": 1,
  "apiKeyId": 1,
  "name": "Premium Rate Limit",
  "algorithm": "TOKEN_BUCKET",
  "maxRequests": 1000,
  "windowDurationSeconds": 60,
  "enabled": true,
  "createdAt": "2026-12-02T23:00:00Z"
}
```

### Delete Policy

```bash
curl -X DELETE http://localhost:8080/api/policies/1 \
  -H "Authorization: Bearer $TOKEN"
```

**Response (204 No Content)** - No body returned

## Analytics

### Get Usage Statistics

```bash
curl "http://localhost:8080/api/analytics/usage?applicationId=1" \
  -H "Authorization: Bearer $TOKEN"
```

**Response (200 OK):**
```json
{
  "applicationId": 1,
  "totalRequests": 5234,
  "blockedRequests": 123,
  "allowedRequests": 5111,
  "blockRate": 2.35,
  "startDate": "2026-12-01",
  "endDate": "2026-12-03"
}
```

### Get Statistics for Date Range

```bash
curl "http://localhost:8080/api/analytics/usage?applicationId=1&startDate=2026-12-01&endDate=2026-12-03" \
  -H "Authorization: Bearer $TOKEN"
```

### Get Request Telemetry

```bash
curl "http://localhost:8080/api/analytics/telemetry?apiKeyId=1&limit=50" \
  -H "Authorization: Bearer $TOKEN"
```

**Response (200 OK):**
```json
[
  {
    "id": 1,
    "apiKeyId": 1,
    "policyId": 1,
    "timestamp": "2026-12-02T23:30:45Z",
    "requestPath": "/api/users",
    "requestMethod": "GET",
    "statusCode": 200,
    "allowed": true,
    "tokensConsumed": 1
  },
  {
    "id": 2,
    "apiKeyId": 1,
    "policyId": 1,
    "timestamp": "2026-12-02T23:30:46Z",
    "requestPath": "/api/users/123",
    "requestMethod": "GET",
    "statusCode": 200,
    "allowed": true,
    "tokensConsumed": 1
  },
  {
    "id": 3,
    "apiKeyId": 1,
    "policyId": 1,
    "timestamp": "2026-12-02T23:30:47Z",
    "requestPath": "/api/users",
    "requestMethod": "POST",
    "statusCode": 429,
    "allowed": false,
    "tokensConsumed": 0
  }
]
```

### Get Top API Keys by Requests

```bash
curl "http://localhost:8080/api/analytics/top-keys?applicationId=1&limit=10" \
  -H "Authorization: Bearer $TOKEN"
```

## Playground

### Test Algorithm Performance

Test how a specific algorithm performs with simulated requests:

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

**Response (200 OK):**
```json
{
  "algorithm": "TOKEN_BUCKET",
  "maxRequests": 100,
  "windowDurationSeconds": 60,
  "simulatedRequests": 150,
  "allowedRequests": 100,
  "blockedRequests": 50,
  "allowedPercentage": 66.67,
  "executionTimeMs": 15
}
```

### Compare Multiple Algorithms

```bash
curl -X POST http://localhost:8080/api/playground/compare \
  -H "Content-Type: application/json" \
  -d '{
    "algorithms": ["TOKEN_BUCKET", "LEAKY_BUCKET", "SLIDING_WINDOW"],
    "maxRequests": 100,
    "windowDurationSeconds": 60,
    "simulatedRequests": 150
  }'
```

**Response (200 OK):**
```json
{
  "results": [
    {
      "algorithm": "TOKEN_BUCKET",
      "allowedRequests": 100,
      "blockedRequests": 50,
      "allowedPercentage": 66.67
    },
    {
      "algorithm": "LEAKY_BUCKET",
      "allowedRequests": 100,
      "blockedRequests": 50,
      "allowedPercentage": 66.67
    },
    {
      "algorithm": "SLIDING_WINDOW",
      "allowedRequests": 100,
      "blockedRequests": 50,
      "allowedPercentage": 66.67
    }
  ]
}
```

## Error Responses

### 400 Bad Request

```json
{
  "timestamp": "2026-12-02T23:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Invalid input: maxRequests must be greater than 0",
  "path": "/api/policies"
}
```

### 401 Unauthorized

```json
{
  "timestamp": "2026-12-02T23:30:00Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Missing or invalid authorization token",
  "path": "/api/applications"
}
```

### 404 Not Found

```json
{
  "timestamp": "2026-12-02T23:30:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Application with id 999 not found",
  "path": "/api/applications/999"
}
```

### 429 Too Many Requests

```json
{
  "timestamp": "2026-12-02T23:30:00Z",
  "status": 429,
  "error": "Too Many Requests",
  "message": "Rate limit exceeded for API key",
  "retryAfter": 45
}
```

## Testing with Postman

1. Import this collection into Postman
2. Set the `token` variable in the Postman environment
3. Create a new application and API key
4. Test all endpoints

**Postman Collection URL:**
```
http://localhost:8080/api/docs/postman-collection.json
```

## Batch Testing Script

```bash
#!/bin/bash

BASE_URL="http://localhost:8080"

# Register user
TOKEN=$(curl -s -X POST $BASE_URL/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "test@example.com",
    "password": "password123"
  }' | jq -r '.token')

echo "Token: $TOKEN"

# Create application
APP=$(curl -s -X POST $BASE_URL/api/applications \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test App",
    "description": "Test"
  }' | jq -r '.id')

echo "Application ID: $APP"

# Generate API key
KEY=$(curl -s -X POST $BASE_URL/api/keys \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{
    \"applicationId\": $APP,
    \"name\": \"Test Key\"
  }" | jq -r '.id')

echo "API Key ID: $KEY"

# Create policy
POLICY=$(curl -s -X POST $BASE_URL/api/policies \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{
    \"apiKeyId\": $KEY,
    \"name\": \"Test Policy\",
    \"algorithm\": \"TOKEN_BUCKET\",
    \"maxRequests\": 100,
    \"windowDurationSeconds\": 60,
    \"enabled\": true
  }" | jq -r '.id')

echo "Policy ID: $POLICY"
```

---

For more information, see [README.md](README.md)
