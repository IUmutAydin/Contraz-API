---
name: header-auth-filter
description: Implement downstream header-based authentication via HeaderAuthFilter + UserPrincipal pattern
---

## When to use
When you need to add HeaderAuthFilter to a downstream service (user-service, debate-service), or create a new downstream service that needs header-based auth.

## Architecture

```
API Gateway validates JWT → adds headers to request:
    X-Gateway-Secret: <shared-secret>
    X-User-Id: <integer>
    X-User-Email: <string>
    X-User-Roles: <comma-separated>

Downstream service HeaderAuthFilter:
    1. Verify X-Gateway-Secret matches configured secret
    2. Read X-User-Id, X-User-Email, X-User-Roles
    3. Create UserPrincipal record → set SecurityContext
    4. Controller uses @AuthenticationPrincipal UserPrincipal currentUser
```

## Files to Create

### 1. UserPrincipal.java

```java
package com.founder.<service>.security;

import org.springframework.security.core.GrantedAuthority;
import java.util.Collection;

public record UserPrincipal(
        Integer id,
        String email,
        Collection<? extends GrantedAuthority> authorities
) {
    public static UserPrincipal of(Integer id, String email, Collection<? extends GrantedAuthority> authorities) {
        return new UserPrincipal(id, email, authorities);
    }
}
```

### 2. HeaderAuthFilter.java

```java
package com.founder.<service>.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class HeaderAuthFilter extends OncePerRequestFilter {

    @Value("${gateway.secret}")
    private String gatewaySecret;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        var secret = request.getHeader("X-Gateway-Secret");
        if (secret == null || !secret.equals(gatewaySecret)) {
            filterChain.doFilter(request, response);
            return;
        }

        var userId = parseInteger(request.getHeader("X-User-Id"));
        var email = request.getHeader("X-User-Email");
        var roles = request.getHeader("X-User-Roles");

        if (userId == null || email == null) {
            filterChain.doFilter(request, response);
            return;
        }

        var authorities = parseRoles(roles);
        var principal = UserPrincipal.of(userId, email, authorities);
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private Integer parseInteger(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<SimpleGrantedAuthority> parseRoles(String roles) {
        if (roles == null || roles.isBlank()) return List.of();
        return java.util.Arrays.stream(roles.split(","))
                .map(String::trim)
                .filter(r -> !r.isEmpty())
                .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                .map(SimpleGrantedAuthority::new)
                .toList();
    }
}
```

### 3. SecurityConfig.java

```java
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
@EnableMethodSecurity(securedEnabled = true)
public class SecurityConfig {

    private final HeaderAuthFilter headerAuthFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(AbstractHttpConfigurer::disable)
            .csrf(AbstractHttpConfigurer::disable)
            .exceptionHandling(ex -> ex.authenticationEntryPoint(customAuthenticationEntryPoint()))
            .authorizeHttpRequests(req ->
                req.requestMatchers("/auth/**", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                   .anyRequest().authenticated()
            )
            .sessionManagement(session -> session.sessionCreationPolicy(STATELESS))
            .addFilterBefore(headerAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationEntryPoint customAuthenticationEntryPoint() {
        return (request, response, authException) -> {
            response.setContentType("application/json");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write(
                "{\"timestamp\":\"" + java.time.Instant.now() + "\",\"error\":\"Unauthorized access\"}"
            );
        };
    }
}
```

**Note:** user-service keeps `PasswordEncoder` bean (for AuthenticationService). debate-service can omit it if no password handling needed.

## Rules

- `gateway.secret` must be in config-server config (shared `application.yml`)
- NO JwtService in downstream services (gateway handles JWT)
- NO AuthenticationProvider / DaoAuthenticationProvider needed in SecurityConfig
- user-service keeps JwtService for token generation, but NOT for request validation
- user-service keeps UserDetailsServiceImpl for AuthenticationService password verification
- Public endpoints (`/auth/**`) must be listed in both gateway config AND downstream SecurityConfig
