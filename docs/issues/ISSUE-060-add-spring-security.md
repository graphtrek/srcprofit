# ISSUE-060: Add Spring Security Authentication

**Created**: 2026-01-10 (Session 1)
**Status**: CLOSED
**Completed**: 2026-01-10
**Priority**: HIGH
**Category**: Feature | Infrastructure
**Blocking**: None

---

## Problem

The SrcProfit application is completely open and unprotected. All endpoints (40+) are publicly accessible without any authentication or authorization. This creates a critical security vulnerability where anyone with network access can:

- View all trading positions and sensitive financial data
- Execute data import operations from brokers
- Calculate and modify positions
- Access actuator endpoints including shutdown
- View all NAV history and P&L information

---

## Root Cause

The application was built as an internal tool without authentication requirements. No Spring Security configuration was implemented, resulting in a completely open application.

---

## Approach

Implemented Spring Security 7.x with the following architecture:

1. **In-memory authentication** - Single admin user configured directly in SecurityConfig
2. **Form-based login** - HTML login page for credential entry
3. **Session management** - HTTP sessions with 30-minute default timeout
4. **CSRF protection** - Disabled only for `/login` endpoint, enabled for all others
5. **Automatic redirect** - Unauthenticated requests to protected endpoints redirect to login
6. **Simplified routing** - Home page (`/`) now requires authentication and redirects to login

### Implementation Steps:

1. Added Spring Security dependencies to `pom.xml`
2. Created `SecurityConfig.java` with:
   - Form login configuration
   - Public endpoint whitelist (`/login`, `/error`, actuator health/info)
   - In-memory admin user (username/password sourced from `ADMIN_USERNAME`/`ADMIN_PASSWORD` env vars)
   - BCrypt password encoding (10 rounds)
   - Single concurrent session per user
3. Created `LoginController.java` for login page rendering
4. Created `login_jte.jte` template with login form
5. Updated `application.yaml` actuator settings for security
6. Updated all controller tests with `@WithMockUser` annotations

---

## Success Criteria

- [x] Spring Security dependency added to pom.xml
- [x] SecurityConfig.java created with proper configuration
- [x] Admin user can log in with credentials from `ADMIN_USERNAME`/`ADMIN_PASSWORD` env vars
- [x] Unauthenticated requests to `/` redirect to `/login`
- [x] After login, user is redirected to `/` (home page)
- [x] All protected endpoints require authentication
- [x] CSRF protection enabled except for `/login`
- [x] Session timeout set to 30 minutes (default)
- [x] All 219 tests passing with security enabled
- [x] Unlimited concurrent sessions allowed (can log in from multiple devices)
- [x] Logout redirects to login page

---

## Acceptance Tests

```java
// Test 1: Unauthenticated request to protected endpoint
@Test
void testUnauthenticatedRedirectsToLogin() throws Exception {
    mockMvc.perform(get("/dashboard/1M"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrlPattern("**/login"));
}

// Test 2: Valid login succeeds
@Test
void testLoginWithValidCredentials() throws Exception {
    mockMvc.perform(post("/login")
        .param("username", "admin")
        .param("password", adminPassword)
        .with(csrf().disabled()))  // CSRF disabled for login
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"));
}

// Test 3: Invalid credentials fail
@Test
void testLoginWithInvalidCredentials() throws Exception {
    mockMvc.perform(post("/login")
        .param("username", "admin")
        .param("password", "wrongpassword")
        .with(csrf().disabled()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrlPattern("**/login?error"));
}

// Test 4: Login page is accessible
@Test
void testLoginPageAccessible() throws Exception {
    mockMvc.perform(get("/login"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("SrcProfit Login")));
}

// Test 5: Authenticated user can access protected endpoints
@Test
@WithMockUser(username = "admin", roles = {"ADMIN"})
void testAuthenticatedCanAccessDashboard() throws Exception {
    mockMvc.perform(get("/dashboard/1M"))
        .andExpect(status().isOk());
}
```

---

## Related Issues

- Blocks: None
- Blocked by: None
- Related: None

---

## Notes

### Configuration Summary

**User Credentials:**
- Sourced from `ADMIN_USERNAME` / `ADMIN_PASSWORD` environment variables (see `docker-compose.env` / `env.properties`, both gitignored). Not committed.
- BCrypt encoded (10 rounds)

**Session Management:**
- Default timeout: 30 minutes
- Concurrent sessions: Unlimited (can log in from multiple devices)
- Session fixation protection: Enabled

**Public Endpoints:**
- `/login` - Login page (GET/POST)
- `/error` - Error page
- `/actuator/health` - Health check
- `/actuator/info` - Application info

**Protected Endpoints:**
- `/` (root) - Home page
- `/index` - Index page
- `/dashboard/{interval}` - Dashboard
- All trading operations
- All data views
- All API endpoints
- All other endpoints

**CSRF Protection:**
- Enabled for all endpoints except `/login`
- Automatically handled by JTE templates for form submissions

### Future Enhancements

- Add role-based access control (USER, ADMIN, ANALYST roles)
- Implement "Remember Me" functionality
- Add password change endpoint
- Switch to database-backed users for multi-user support
- Add OAuth2/SSO integration
- Implement account lockout after failed login attempts
- Add audit logging for authentication events

### Testing Results

✅ All 219 tests passing
- 0 failures
- 0 errors
- 8 skipped (expected)

### Build Status

✅ Clean build successful with no warnings (except deprecation notes unrelated to security)

### Session Timeout Configuration

If you need to change the session timeout from the default 30 minutes, add to `application.yaml`:

```yaml
server:
  servlet:
    session:
      timeout: 30m  # Options: 30m, 1h, 2h, 8h, etc.
```

---

**Implementation completed on**: 2026-01-10
**Tested and verified**: All functionality working as expected
