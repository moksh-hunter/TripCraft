# Security walkthrough

The public showcase starts without a database. [ShowcaseSecurity](../src/main/java/com/tripcraft/account/ShowcaseSecurity.java) supplies a security filter chain with no authentication or mutation handlers. Account and trip controllers exist only in `mysql` or `mysql-test`. [AccountSecurity](../src/main/java/com/tripcraft/account/AccountSecurity.java) protects the private workspace in both profiles.

```mermaid
sequenceDiagram
    Browser->>Filters: POST login with CSRF token
    Filters->>Manager: UsernamePasswordAuthenticationToken
    Manager->>Provider: Rate-limit, then authenticate
    Provider->>UserDetailsService: Lookup normalized email
    UserDetailsService-->>Provider: AccountPrincipal and encoded password
    Provider->>Provider: BCryptPasswordEncoder.matches
    Provider-->>Manager: Authenticated principal
    Manager-->>Filters: Clear credentials
    Filters-->>Browser: Rotate session ID and redirect to My trips
```

Form login uses Spring Security's `UsernamePasswordAuthenticationFilter`. The `AuthenticationManager` is a `ProviderManager` with a throttled provider delegating to `DaoAuthenticationProvider`. The `UserDetailsService` maps a database user to [AccountPrincipal](../src/main/java/com/tripcraft/account/AccountPrincipal.java) with its stable account ID. BCrypt costs 12 for new hashes. Registration requires at least 12 characters, a matching confirmation and at most 72 UTF-8 bytes. The database unique normalized email key arbitrates concurrent registrations. Invalid legacy hashes do not sign in.

The [throttle](../src/main/java/com/tripcraft/account/LoginThrottle.java) reserves attempts before hashing. Each ten-minute in-memory window permits eight attempts per normalized identifier and forty per connection source. Successful login clears the identifier counter. The map is bounded, and failure and throttling use the same public message. The source is the servlet remote address. A deployed reverse proxy needs a reviewed trusted-address policy. Multi-instance deployment requires a shared rate limiter and session-revocation policy.

Spring Security saves the `SecurityContext` in the HTTP session, rotates the session ID after authentication, and clears credentials from the authenticated token. Session tracking is cookie-only with HTTP-only and SameSite=Lax. The local cookie supports HTTP. Set `TRIPCRAFT_SECURE_COOKIE=true` behind HTTPS. Sessions expire after 30 minutes of inactivity. Successful login redirects to the fixed `/trips` destination. POST logout invalidates the session. Password changes require the current password and expire registered sessions before redirecting to login.

CSRF is active on database-enabled form submissions. Thymeleaf's Spring request-data processor inserts tokens for POST forms. Anonymous private reads redirect to sign-in. Ownership failures and missing trips return the same 404. A missing CSRF token returns 403, and stale writes return 409. The authenticated principal supplies the owner ID to every service call, and the repository scopes queries to it. The browser can submit neither a new owner nor a currency override.

Email is read-only. Hibernate's JDBC error logger is disabled because MySQL can include the normalized address in duplicate-key warnings. The registration controller translates duplicate keys into public form feedback. Recovery or verification belongs to a later reviewed workflow with one-time expiring tokens and a permitted zero-cost delivery strategy. Restricted Actuator endpoints remain unexposed. [Profile and test setup](TESTING.md) · [Workspace tests](../src/test/java/com/tripcraft/trip/TripWorkspaceIT.java)
