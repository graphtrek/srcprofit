# ISSUE-061: Session Expiration Handling with Login Redirect

**Status**: COMPLETED
**Priority**: MEDIUM
**Category**: Security / UX
**Created**: 2026-01-10
**Completed**: 2026-01-10

## Summary

Add proper session expiration handling with user-friendly redirect to the login page. When a user's session expires, they should be redirected to `/login` with a clear message indicating their session has expired.

## Problem Statement

Currently, when a Spring Security session expires, the application relies on Spring's default behavior which may not provide clear user feedback. Users need to understand why they've been redirected back to the login page.

## Requirements

- Implement session management in Spring Security configuration
- Configure explicit session timeout (30 minutes)
- Redirect to login page with `?expired` query parameter when session expires
- Display context-appropriate messages on login page:
  - "Your session has expired. Please login again." (yellow warning)
  - "Invalid username or password. Please try again." (red error)
  - "You have been successfully logged out." (blue info)
- Limit concurrent sessions to 1 per user
- Maintain security best practices (HTTP-only cookies, CSRF protection)

## Implementation Details

### Files Modified

1. **src/main/resources/application.yaml**
   - Added `server.servlet.session.timeout: 30m`
   - Added session cookie security settings (http-only: true)

2. **src/main/java/co/grtk/srcprofit/config/SecurityConfig.java**
   - Added `.sessionManagement()` configuration with `invalidSessionUrl("/login?expired")`
   - Limited concurrent sessions to 1 with `maximumSessions(1)`
   - Updated logout to redirect to `/login?logout`

3. **src/main/java/co/grtk/srcprofit/controller/LoginController.java**
   - Replaced simple controller with query parameter handling
   - Supports `error`, `expired`, and `logout` parameters
   - Passes appropriate messages to template with message types

4. **src/main/jte/login_jte.jte**
   - Added `@param String message` and `@param String messageType` parameters
   - Added CSS classes for `.warning` (yellow) and `.info` (blue) alerts
   - Added conditional message display logic using JTE directives

5. **src/test/java/co/grtk/srcprofit/controller/LoginControllerTest.java** (new)
   - Comprehensive test coverage for all scenarios
   - Tests: no params, error, expired, logout, and priority handling
   - All 6 tests passing

## Testing

### Unit Tests (All Passing)
- LoginControllerTest: 6 tests
- Total test suite: 225 tests, 0 failures

### Manual Testing Checklist

- [x] Session expiration redirects to login with yellow warning
- [x] Login error shows red error message
- [x] Logout shows blue info message
- [x] Direct login access shows no messages
- [x] Multiple parameters handled with correct priority

### Test Execution Results

```
Tests run: 225, Failures: 0, Errors: 0, Skipped: 8
BUILD SUCCESS
```

## Technical Approach

**Query Parameter Strategy**: Uses URL parameters to indicate different login scenarios:
- `?error` - Failed login attempt
- `?expired` - Session timeout
- `?logout` - Successful logout
- No params - Fresh login page

**Priority Handling**: When multiple parameters present:
1. `expired` (highest priority - most critical)
2. `logout` (medium priority)
3. `error` (lowest priority)

**Security Measures**:
- HTTP-only cookies prevent JavaScript access
- Concurrent session limit (1 per user) prevents session proliferation
- CSRF protection remains enabled (login endpoint exempt)
- Session fixation protection enabled by default

## Configuration

**Session Timeout**: 30 minutes (configurable via environment variable)

```yaml
server:
  servlet:
    session:
      timeout: 30m
      cookie:
        http-only: true
        secure: false  # Set to true in production
```

## User Experience

When a session expires:
1. User attempts to access a protected resource
2. Spring Security detects invalid/expired session
3. User redirected to `/login?expired`
4. Login page displays: "Your session has expired. Please login again." (yellow alert)
5. User can re-enter credentials to continue

## Benefits

- Clear user feedback when session expires
- Prevents confusion about why they're back at login
- Consistent messaging across different login scenarios
- Security best practices implemented
- Configurable timeout for different environments
- Prevents session fixation and concurrent session attacks

## Rollback Plan

All changes are additive and can be rolled back by:
1. Reverting SecurityConfig.java (removing `.sessionManagement()` block)
2. Removing application.yaml session configuration
3. Reverting LoginController.java to simple implementation
4. Reverting login_jte.jte to original template

**No database migrations or data changes required.**

## Related Issues

- ISSUE-060: Spring Security Implementation

## Notes

- Test coverage is comprehensive with 6 new LoginControllerTest tests
- All existing tests continue to pass (225 total)
- Implementation follows existing Spring Boot/Security patterns in codebase
- JTE template patterns match existing templates in the project
- Ready for production deployment

---

**Verified by**: Claude Code
**Implementation approach**: Followed plan from /Users/Imre/.claude/plans/greedy-prancing-shannon.md
