package com.founder.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RouteConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("user-service-auth", r -> r
                        .path("/api/v1/auth/**")
                        .uri("lb://user-service"))
                .route("user-service", r -> r
                        .path("/api/v1/user/**", "/api/v1/users/**")
                        .uri("lb://user-service"))
                .route("user-service-clubs", r -> r
                        .path("/api/v1/clubs/**")
                        .uri("lb://user-service"))
                .route("debate-service-admin-moderation", r -> r
                        .path("/api/v1/admin/moderation/content/debates/**")
                        .uri("lb://debate-service"))
                .route("user-service-moderation", r -> r
                        .path("/api/v1/admin/**")
                        .uri("lb://user-service"))
                .route("debate-service", r -> r
                        .path("/api/v1/debates/**", "/api/v1/presence/**")
                        .uri("lb://debate-service"))
                .route("ws-notification-service", r -> r
                        .path("/ws/notifications", "/ws/notifications/**")
                        .filters(f -> f.rewritePath(
                                "/ws/notifications(?<segment>/?.*)",
                                "/api/v1/ws${segment}"))
                        .uri("lb://notification-service"))
                .route("ws-debate-service", r -> r
                        .path("/ws/debate", "/ws/debate/**")
                        .filters(f -> f.prefixPath("/api/v1"))
                        .uri("lb://debate-service"))
                .route("user-service-api-docs", r -> r
                        .path("/v3/api-docs/user")
                        .filters(f -> f.rewritePath("/v3/api-docs/user", "/api/v1/v3/api-docs/user"))
                        .uri("lb://user-service"))
                .route("file-service", r -> r
                        .path("/api/v1/files/**")
                        .uri("lb://file-service"))
                .route("notification-service", r -> r
                        .path("/api/v1/notifications/**")
                        .uri("lb://notification-service"))
                .route("file-service-api-docs", r -> r
                        .path("/v3/api-docs/file")
                        .filters(f -> f.rewritePath("/v3/api-docs/file", "/api/v1/v3/api-docs/file"))
                        .uri("lb://file-service"))
                .route("notification-service-api-docs", r -> r
                        .path("/v3/api-docs/notification")
                        .filters(f -> f.rewritePath("/v3/api-docs/notification", "/api/v1/v3/api-docs/notification"))
                        .uri("lb://notification-service"))
                .route("debate-service-api-docs", r -> r
                        .path("/v3/api-docs/debate")
                        .filters(f -> f.rewritePath("/v3/api-docs/debate", "/api/v1/v3/api-docs/debate"))
                        .uri("lb://debate-service"))
                .build();
    }
}
