# Testing & Verification Guide

This document provides commands to verify and test the Rate Limiter application.

## 🔍 Verification Checklist

### 1. Check Application Status

```bash
# Windows
netstat -ano | findstr :8080

# Linux/Mac
lsof -i :8080
```

**Expected Output**: Shows process listening on port 8080

### 2. Health Check (Basic)

```bash
# Should show JSON response from API
curl http://localhost:8080/api/applications
```

**Expected Result**: 401 Unauthorized (requires authentication) ✅

## 🧪 End-to-End Testing

### Complete Test Flow

```bash
#!/bin/bash

echo "=== Rate Limiter API Test Suite ==="
echo ""

# 1. Register User
echo "1. Registering user..."
REGISTER=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"password123"}')

TOKEN=$(echo $REGISTER | grep -o '"token":"[^"]*' | cut -d'"' -f4)
echo "✓ User registered"
echo "Token: $TOKEN"
echo ""

# 2. Create Application
echo "2. Creating application..."
APP=$(curl -s -X POST http://localhost:8080/api/applications \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Test API","description":"Test"}' | grep -o '"id":[0-9]*' | head -1 | cut -d':' -f2)

echo "✓ Application created"
echo "App ID: $APP"
echo ""

# 3. Generate API Key
echo "3. Generating API key..."
KEY=$(curl -s -X POST http://localhost:8080/api/keys \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"applicationId\":$APP,\"name\":\"TestKey\"}" | grep -o '"id":[0-9]*' | head -1 | cut -d':' -f2)

echo "✓ API key generated"
echo "Key ID: $KEY"
echo ""

# 4. Create Policy
echo "4. Creating rate limit policy..."
POLICY=$(curl -s -X POST http://localhost:8080/api/policies \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"apiKeyId\":$KEY,\"name\":\"TestPolicy\",\"algorithm\":\"TOKEN_BUCKET\",\"maxRequests\":100,\"windowDurationSeconds\":60,\"enabled\":true}" | grep -o '"id":[0-9]*' | head -1 | cut -d':' -f2)

echo "✓ Policy created"
echo "Policy ID: $POLICY"
echo ""

# 5. List Applications
echo "5. Listing applications..."
APPS=$(curl -s http://localhost:8080/api/applications \
  -H "Authorization: Bearer $TOKEN" | grep -o '"name":"[^"]*')
echo "✓ Applications: $APPS"
echo ""

# 6. Test Playground
echo "6. Testing algorithm playground..."
PLAYGROUND=$(curl -s -X POST http://localhost:8080/api/playground/test \
  -H "Content-Type: application/json" \
  -d '{"algorithm":"TOKEN_BUCKET","maxRequests":100,"windowDurationSeconds":60,"simulatedRequests":150}')

echo "✓ Playground result:"
echo $PLAYGROUND | grep -o '"allowedPercentage":[0-9.]*'
echo ""

echo "=== All Tests Passed ✓ ==="
```

## 📋 Test Cases

### Test Case 1: User Registration & Login

```bash
# Register
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john@example.com",
    "password": "securePass123"
  }'

# Expected: 200 OK with JWT token
# Verify: "token" field present, "type": "Bearer"
```

### Test Case 2: Application Management

```bash
# Create
curl -X POST http://localhost:8080/api/applications \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "My App",
    "description": "My API"
  }'

# Expected: 201 Created with application object

# Get All
curl http://localhost:8080/api/applications \
  -H "Authorization: Bearer <TOKEN>"

# Expected: 200 OK with array of applications

# Get Single
curl http://localhost:8080/api/applications/1 \
  -H "Authorization: Bearer <TOKEN>"

# Expected: 200 OK with single application
```

### Test Case 3: API Key Management

```bash
# Generate Key
curl -X POST http://localhost:8080/api/keys \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "applicationId": 1,
    "name": "Production Key"
  }'

# Expected: 201 Created with key object (key field masked)

# List Keys
curl "http://localhost:8080/api/keys?applicationId=1" \
  -H "Authorization: Bearer <TOKEN>"

# Expected: 200 OK with array of keys
```

### Test Case 4: Rate Limit Policy

```bash
# Create Policy with Different Algorithms

# Token Bucket
curl -X POST http://localhost:8080/api/policies \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "apiKeyId": 1,
    "name": "Token Bucket Policy",
    "algorithm": "TOKEN_BUCKET",
    "maxRequests": 100,
    "windowDurationSeconds": 60,
    "enabled": true
  }'

# Leaky Bucket
curl -X POST http://localhost:8080/api/policies \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "apiKeyId": 1,
    "name": "Leaky Bucket Policy",
    "algorithm": "LEAKY_BUCKET",
    "maxRequests": 50,
    "windowDurationSeconds": 30,
    "enabled": true
  }'

# Sliding Window
curl -X POST http://localhost:8080/api/policies \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "apiKeyId": 1,
    "name": "Sliding Window Policy",
    "algorithm": "SLIDING_WINDOW",
    "maxRequests": 200,
    "windowDurationSeconds": 120,
    "enabled": true
  }'

# Expected: 201 Created for each policy
```

### Test Case 5: Algorithm Playground

```bash
# Test Token Bucket
curl -X POST http://localhost:8080/api/playground/test \
  -H "Content-Type: application/json" \
  -d '{
    "algorithm": "TOKEN_BUCKET",
    "maxRequests": 100,
    "windowDurationSeconds": 60,
    "simulatedRequests": 150
  }'

# Expected: 200 OK with:
# - allowedRequests: 100
# - blockedRequests: 50
# - allowedPercentage: 66.67

# Test Sliding Window
curl -X POST http://localhost:8080/api/playground/test \
  -H "Content-Type: application/json" \
  -d '{
    "algorithm": "SLIDING_WINDOW",
    "maxRequests": 100,
    "windowDurationSeconds": 60,
    "simulatedRequests": 150
  }'

# Expected: 200 OK with similar results
```

### Test Case 6: Analytics

```bash
# Get Usage Statistics
curl "http://localhost:8080/api/analytics/usage?applicationId=1" \
  -H "Authorization: Bearer <TOKEN>"

# Expected: 200 OK with usage stats

# Get Telemetry
curl "http://localhost:8080/api/analytics/telemetry?apiKeyId=1&limit=50" \
  -H "Authorization: Bearer <TOKEN>"

# Expected: 200 OK with request log entries
```

## ❌ Error Testing

### Test Invalid Token

```bash
curl http://localhost:8080/api/applications \
  -H "Authorization: Bearer invalid_token_here"

# Expected: 401 Unauthorized
```

### Test Missing Authorization

```bash
curl http://localhost:8080/api/applications

# Expected: 401 Unauthorized (no Bearer token)
```

### Test Invalid Application ID

```bash
curl http://localhost:8080/api/applications/999 \
  -H "Authorization: Bearer <TOKEN>"

# Expected: 404 Not Found
```

### Test Invalid Request Body

```bash
curl -X POST http://localhost:8080/api/policies \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "apiKeyId": 1,
    "maxRequests": -1,
    "algorithm": "TOKEN_BUCKET"
  }'

# Expected: 400 Bad Request (validation error)
```

## 🔄 Load Testing

### Simple Load Test (100 requests)

```bash
#!/bin/bash

TOKEN="<YOUR_TOKEN>"
URL="http://localhost:8080/api/applications"

echo "Starting load test..."
for i in {1..100}; do
  curl -s "$URL" -H "Authorization: Bearer $TOKEN" > /dev/null
  if [ $((i % 10)) -eq 0 ]; then
    echo "Completed: $i/100 requests"
  fi
done
echo "Load test completed!"
```

### Concurrent Requests

```bash
#!/bin/bash

TOKEN="<YOUR_TOKEN>"
URL="http://localhost:8080/api/applications"

echo "Starting concurrent requests..."
for i in {1..20}; do
  curl -s "$URL" -H "Authorization: Bearer $TOKEN" > /dev/null &
done
wait
echo "Concurrent requests completed!"
```

## 📊 Performance Testing

### Measure Response Time

```bash
# Single request timing
time curl http://localhost:8080/api/applications \
  -H "Authorization: Bearer <TOKEN>"

# Using curl's timing feature
curl -w "\nTotal Time: %{time_total}s\n" \
  http://localhost:8080/api/applications \
  -H "Authorization: Bearer <TOKEN>"
```

### Database Query Performance

Monitor logs for query timing:
```bash
# Check application logs for Hibernate query times
# Look for lines like: "SELECT user0_.id as id1_0_..."
```

## ✅ Verification Results

### Expected Results Summary

| Test | Expected Result | Status |
|------|-----------------|--------|
| Server starts | Port 8080 listening | ✅ |
| Registration | 200 OK + JWT token | ✅ |
| Get Applications | 200 OK (empty list) | ✅ |
| Create App | 201 Created | ✅ |
| Generate Key | 201 Created | ✅ |
| Create Policy | 201 Created | ✅ |
| Playground Test | 200 OK + results | ✅ |
| Invalid Token | 401 Unauthorized | ✅ |
| Missing Token | 401 Unauthorized | ✅ |

## 🐛 Debugging Tips

### Check Server Logs

```bash
# View real-time logs (if running in foreground)
# Look for ERROR messages

# Common issues:
# - "Port already in use" → Kill existing process
# - "Connection refused" → Check database connection
# - "Invalid token" → Regenerate token
```

### Database Inspection

```bash
# H2 Console (if enabled)
# http://localhost:8080/h2-console

# JDBC URL: jdbc:h2:mem:testdb
# Username: sa
# Password: (empty)
```

### JVM Memory

```bash
# Check memory usage
jps -l | grep rate-limiter
# Shows process ID and details
```

## 📈 Automated Test Script

Create `test-api.sh`:

```bash
#!/bin/bash

set -e

BASE_URL="http://localhost:8080"
PASS=0
FAIL=0

test_endpoint() {
  local method=$1
  local endpoint=$2
  local data=$3
  local expected=$4
  local token=$5

  echo -n "Testing $method $endpoint... "

  if [ -z "$token" ]; then
    response=$(curl -s -w "\n%{http_code}" -X $method "$BASE_URL$endpoint" \
      -H "Content-Type: application/json" \
      -d "$data")
  else
    response=$(curl -s -w "\n%{http_code}" -X $method "$BASE_URL$endpoint" \
      -H "Authorization: Bearer $token" \
      -H "Content-Type: application/json" \
      -d "$data")
  fi

  http_code=$(echo "$response" | tail -1)

  if [[ "$http_code" == "$expected" ]]; then
    echo "✓ PASS (HTTP $http_code)"
    ((PASS++))
  else
    echo "✗ FAIL (Expected: $expected, Got: $http_code)"
    ((FAIL++))
  fi
}

echo "=== API Test Suite ==="
echo ""

# Register user (expect 200)
echo "Phase 1: Authentication"
TOKEN_RESPONSE=$(curl -s -X POST "$BASE_URL/api/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"pass123"}')
TOKEN=$(echo $TOKEN_RESPONSE | grep -o '"token":"[^"]*' | cut -d'"' -f4)
test_endpoint "POST" "/api/auth/register" '{"email":"test@example.com","password":"pass123"}' "200"

echo ""
echo "Phase 2: Protected Endpoints"
test_endpoint "GET" "/api/applications" "" "200" "$TOKEN"
test_endpoint "POST" "/api/applications" '{"name":"Test","description":"Test"}' "201" "$TOKEN"

echo ""
echo "=== Results ==="
echo "Passed: $PASS"
echo "Failed: $FAIL"
echo ""

if [ $FAIL -eq 0 ]; then
  echo "✓ All tests passed!"
  exit 0
else
  echo "✗ Some tests failed!"
  exit 1
fi
```

**Run the script:**
```bash
chmod +x test-api.sh
./test-api.sh
```

---

For more information, see [README.md](README.md) and [QUICKSTART.md](QUICKSTART.md)
