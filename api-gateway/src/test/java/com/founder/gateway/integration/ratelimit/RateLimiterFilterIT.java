package com.founder.gateway.integration.ratelimit;

import com.founder.gateway.config.BaseIT;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterFilterIT extends BaseIT {

    @Test
    void authRoute_withinCapacity_shouldReturn200() {
        for (int i = 0; i < 3; i++) {
            webTestClient.get()
                    .uri("/api/v1/auth/login")
                    .exchange()
                    .expectStatus().value(status -> assertThat(status).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        }
    }

    @Test
    void authRoute_exceedsCapacity_shouldReturn429() {
        for (int i = 0; i < 3; i++) {
            webTestClient.get().uri("/api/v1/auth/login").exchange();
        }

        webTestClient.get()
                .uri("/api/v1/auth/login")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS)
                .expectHeader().value("Retry-After", value -> assertThat(value).isEqualTo("60"))
                .expectBody()
                .jsonPath("$.businessErrorCode").isEqualTo(700)
                .jsonPath("$.businessErrorDescription").isEqualTo("Too many requests")
                .jsonPath("$.error").isEqualTo("Too many requests");
    }

    @Test
    void userRoute_withinCapacity_shouldPass() {
        for (int i = 0; i < 5; i++) {
            webTestClient.get()
                    .uri("/api/v1/user/me")
                    .header("X-User-Id", "1")
                    .header("X-User-Email", "test@test.com")
                    .header("X-User-Roles", "USER")
                    .header("X-Gateway-Secret", "test-gateway-secret")
                    .exchange()
                    .expectStatus().value(status -> assertThat(status).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        }
    }

    @Test
    void userRoute_exceedsCapacity_shouldReturn429() {
        for (int i = 0; i < 5; i++) {
            webTestClient.get()
                    .uri("/api/v1/user/me")
                    .header("X-User-Id", "1")
                    .header("X-User-Email", "test@test.com")
                    .header("X-User-Roles", "USER")
                    .header("X-Gateway-Secret", "test-gateway-secret")
                    .exchange();
        }

        webTestClient.get()
                .uri("/api/v1/user/me")
                .header("X-User-Id", "1")
                .header("X-User-Email", "test@test.com")
                .header("X-User-Roles", "USER")
                .header("X-Gateway-Secret", "test-gateway-secret")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void differentUsers_shouldBeIndependent() {
        for (int i = 0; i < 5; i++) {
            webTestClient.get()
                    .uri("/api/v1/user/me")
                    .header("X-User-Id", "1")
                    .header("X-User-Email", "user1@test.com")
                    .header("X-User-Roles", "USER")
                    .header("X-Gateway-Secret", "test-gateway-secret")
                    .exchange();
        }

        webTestClient.get()
                .uri("/api/v1/user/me")
                .header("X-User-Id", "2")
                .header("X-User-Email", "user2@test.com")
                .header("X-User-Roles", "USER")
                .header("X-Gateway-Secret", "test-gateway-secret")
                .exchange()
                .expectStatus().value(status -> assertThat(status).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS));
    }

    @Test
    void differentRoutes_shouldBeIndependent() {
        for (int i = 0; i < 3; i++) {
            webTestClient.get().uri("/api/v1/auth/login").exchange();
        }

        webTestClient.get()
                .uri("/api/v1/debates/1")
                .header("X-User-Id", "99")
                .header("X-User-Email", "test@test.com")
                .header("X-User-Roles", "USER")
                .header("X-Gateway-Secret", "test-gateway-secret")
                .exchange()
                .expectStatus().value(status -> assertThat(status).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS));
    }

    @Test
    void unconfiguredPath_shouldPassWithoutLimit() {
        for (int i = 0; i < 20; i++) {
            webTestClient.get()
                    .uri("/v3/api-docs/user")
                    .exchange()
                    .expectStatus().value(status -> assertThat(status).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        }
    }
}
