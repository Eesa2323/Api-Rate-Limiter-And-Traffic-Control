# Rate Limiter Java - Startup Checklist

## ✅ Pre-Startup Checklist

Before running the application, verify these prerequisites:

### System Requirements
- [ ] Java 17+ installed (`java -version`)
- [ ] Maven 3.6+ installed (or `mvnw` available)
- [ ] Port 8080 is available
- [ ] At least 4GB RAM available
- [ ] 100MB free disk space

### Verification Commands

```bash
# Check Java
java -version
# Should show: Java 17.x.x

# Check Maven (if not using mvnw)
mvn -version
# Should show: Maven 3.6+

# Check port availability (Windows)
netstat -ano | findstr :8080
# Should show nothing (port is free)
```

---

## 🚀 Startup Steps

### Step 1: Build the Project (First Time Only)

```bash
# Navigate to project directory
cd c:\Users\Eesa\Documents\rate-limiter-java

# Build the project
./mvnw clean package -DskipTests
```

**Expected Output:**
```
[INFO] BUILD SUCCESS
[INFO] Total time: XX.XXXs
[INFO] Finished at: YYYY-MM-DDTHH:MM:SSZ
```

**Verify Build:**
- Look for JAR file at: `target/rate-limiter-0.0.1-SNAPSHOT.jar`
- Size should be ~74 MB
- Build time: ~19 seconds

### Step 2: Start the Application

```bash
# Run the JAR file
java -jar target/rate-limiter-0.0.1-SNAPSHOT.jar
```

**Expected Startup Output:**
```
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot :: (v4.2.0)

... initialization log lines ...

Tomcat started on port 8080 (http) with context path '/'
Started RateLimiterApplication in X.XXX seconds
```

**When you see "Tomcat started on port 8080", the app is ready! ✅**

### Step 3: Verify Application is Running

**Option A: Check Port**
```bash
# Windows
netstat -ano | findstr :8080

# Should show: TCP    0.0.0.0:8080           0.0.0.0:0              LISTENING
```

**Option B: Health Check**
```bash
curl http://localhost:8080/api/applications
# Should get 401 Unauthorized (requires token)
```

**Option C: Browser Check**
```
http://localhost:8080/api/applications
# Should show: "Unauthorized" or empty page (expected)
```

---

## 📝 First Time Setup (Complete Workflow)

After the application starts, run these commands in a new terminal:

### 1. Register a User
```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"password123"}'
```

**Save the token from the response!**

```json
{
  "token": "eyJhbGciOiJIUzUxMiJ9...",
  "type": "Bearer",
  "expiresIn": 86400000
}
```

### 2. Create an Application
```bash
curl -X POST http://localhost:8080/api/applications \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Test API","description":"My first API"}'
```

### 3. Test Playground
```bash
curl -X POST http://localhost:8080/api/playground/test \
  -H "Content-Type: application/json" \
  -d '{
    "algorithm":"TOKEN_BUCKET",
    "maxRequests":100,
    "windowDurationSeconds":60,
    "simulatedRequests":150
  }'
```

**You should get back algorithm test results! ✅**

---

## 🐛 Troubleshooting Startup Issues

### Issue: "Port 8080 is already in use"

**Solution:**
```bash
# Find process using port 8080
netstat -ano | findstr :8080

# Kill the process (replace XXXX with PID)
taskkill /PID XXXX /F

# Try running again
java -jar target/rate-limiter-0.0.1-SNAPSHOT.jar
```

### Issue: "Build failed: Release version 21 not supported"

**Solution:** Already fixed! Use this version:
```bash
# This project is configured for Java 17
java -version  # Should show 17.x.x
```

### Issue: "Cannot find or load main class"

**Solution:**
```bash
# Verify JAR file exists
dir target\rate-limiter-0.0.1-SNAPSHOT.jar

# Verify file size is ~74 MB
# If not found or wrong size, rebuild:
./mvnw clean package -DskipTests
```

### Issue: "Connection refused" on API calls

**Solution:**
1. Check if app is still running (look for "Tomcat started")
2. Verify port 8080 is listening: `netstat -ano | findstr :8080`
3. Wait 2-3 seconds after startup before making API calls

### Issue: Slow startup or high memory usage

**Solution:**
```bash
# Run with custom memory settings
java -Xmx1024m -Xms512m -jar target/rate-limiter-0.0.1-SNAPSHOT.jar
```

---

## 🔄 Stopping and Restarting

### Stop the Application

**Option A: Running in Terminal**
```bash
# Press Ctrl + C in the terminal
```

**Option B: Running in Background**
```bash
# Windows - Find and kill the process
tasklist | findstr java
taskkill /PID XXXX /F

# Linux/Mac
ps aux | grep rate-limiter
kill XXXX
```

### Restart the Application

```bash
# No need to rebuild - just run again
java -jar target/rate-limiter-0.0.1-SNAPSHOT.jar
```

---

## 📊 Startup Performance

| Component | Expected Time |
|-----------|---------------|
| **Build** | 15-25 seconds |
| **Startup** | 10-15 seconds |
| **First API Call** | <100ms |
| **Total** | 30-40 seconds |

---

## 📋 Startup Validation Checklist

After the app starts, verify:

- [ ] Terminal shows "Tomcat started on port 8080"
- [ ] No ERROR messages in logs
- [ ] Port 8080 is listening (`netstat` shows it)
- [ ] Can register user successfully (gets JWT token)
- [ ] Can create application
- [ ] Can access playground endpoint
- [ ] Database tables are created (H2 in-memory)

---

## 🌐 Application URLs

| Endpoint | URL | Public |
|----------|-----|--------|
| **Applications** | http://localhost:8080/api/applications | No (needs token) |
| **Auth Register** | http://localhost:8080/api/auth/register | Yes |
| **Auth Login** | http://localhost:8080/api/auth/login | Yes |
| **Playground** | http://localhost:8080/api/playground/test | Yes |
| **API Keys** | http://localhost:8080/api/keys | No (needs token) |
| **Policies** | http://localhost:8080/api/policies | No (needs token) |
| **Analytics** | http://localhost:8080/api/analytics/usage | No (needs token) |

---

## 🔐 Default Security Settings

| Setting | Value |
|---------|-------|
| **JWT Expiration** | 24 hours |
| **Password Hashing** | BCrypt |
| **CSRF Protection** | Enabled |
| **CORS** | Enabled for all origins |
| **Session Type** | Stateless (JWT) |

---

## 💾 Database Information

**Development (Default):**
- Type: H2 in-memory
- URL: `jdbc:h2:mem:testdb`
- Username: `sa`
- Password: (empty)
- Tables: Auto-created on startup

**Data Persistence:**
- In-memory database loses data on restart
- Perfect for testing and development
- Use PostgreSQL for persistent data

---

## 📚 Documentation During Startup

After successful startup:

1. **Quick Start**: Read [QUICKSTART.md](QUICKSTART.md)
2. **API Testing**: Follow [API-EXAMPLES.md](API-EXAMPLES.md)
3. **Full Docs**: See [README.md](README.md)
4. **Testing Guide**: Check [TESTING.md](TESTING.md)

---

## ⚡ Quick Command Reference

```bash
# Build
./mvnw clean package -DskipTests

# Run
java -jar target/rate-limiter-0.0.1-SNAPSHOT.jar

# Test
curl http://localhost:8080/api/applications

# Docker
docker-compose up -d

# Stop (Ctrl + C in terminal)
# Or: taskkill /PID XXXX /F
```

---

## 🎯 Next Steps After Startup

1. ✅ Verify app is running
2. ✅ Register a user
3. ✅ Create an application
4. ✅ Generate an API key
5. ✅ Create a rate limit policy
6. ✅ Test the playground
7. ✅ Explore analytics

See [QUICKSTART.md](QUICKSTART.md) for detailed instructions.

---

## 📞 Support

If you encounter issues:

1. Check [TESTING.md](TESTING.md) troubleshooting section
2. Review logs for ERROR messages
3. Verify prerequisites are met
4. Check port 8080 is available
5. Ensure Java 17+ is installed

---

## ✨ Success Indicators

Your setup is successful when you see:

✅ "Tomcat started on port 8080"  
✅ Ports 8080 is listening  
✅ Can register a user and get JWT token  
✅ Can create applications  
✅ Can access playground without authentication  
✅ Can get analytics with token  

---

**Status**: Ready to Start! 🚀

**Next Step**: [Go to QUICKSTART.md →](QUICKSTART.md)

---

Last Updated: December 2, 2026
