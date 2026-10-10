package com.founder.userservice.integration.controller.authentication;

import com.fasterxml.jackson.databind.JsonNode;
import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.authentication.AuthenticationRequest;
import com.founder.userservice.dto.request.authentication.RefreshTokenRequest;
import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.dto.request.authentication.ForgotPasswordRequest;
import com.founder.userservice.dto.request.authentication.PasswordResetRequest;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.authentication.TokenType;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.repository.authentication.RefreshTokenRepository;
import com.founder.userservice.repository.authentication.TokenRepository;
import com.founder.userservice.repository.legal.LegalAcceptanceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthenticationControllerIT extends BaseIT {

    @Autowired
    TokenRepository tokenRepository;
    @Autowired
    RefreshTokenRepository refreshTokenRepository;
    @Autowired
    LegalAcceptanceRepository legalAcceptanceRepository;

    @Test
    void register_validRequest_returns202() throws Exception {
        var request = registrationRequest("John", "Doe", "johndoe", LocalDate.of(1995, 5, 15),
                "john@example.com", "Password123!");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isAccepted());

        var user = userRepository.findByEmail("john@example.com");
        assertThat(user).isPresent();
        assertThat(user.get().isEnabled()).isFalse();
        assertThat(user.get().getAccountStatus()).isEqualTo(AccountStatus.PENDING_ACTIVATION);
        assertThat(user.get().getFirstName()).isEqualTo("John");
        assertThat(user.get().getUserNameField()).isEqualTo("johndoe");

        var token = tokenRepository.findByUserIdAndTypeAndStatus(
                user.get().getId(), TokenType.ACTIVATION, TokenStatus.PENDING);
        assertThat(token).isNotEmpty();
        assertThat(legalAcceptanceRepository.findAllByUser_IdOrderByAcceptedAtDesc(user.get().getId()))
                .hasSize(2);
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        saveUser("john@example.com", "John", "Doe");
        var request = registrationRequest("Jane", "Doe", "janedoe", LocalDate.of(1995, 5, 15),
                "john@example.com", "Password456!");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.message").value("User already exists"));
    }

    @Test
    void register_invalidEmail_returns400() throws Exception {
        var request = registrationRequest("John", "Doe", "johndoe2", LocalDate.of(1995, 5, 15),
                "not-an-email", "Password123!");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_underageUser_returns403WithoutCreatingAccount() throws Exception {
        var request = registrationRequest("Young", "User", "young_user",
                LocalDate.now().minusYears(18).plusDays(1), "young@example.com", "Password123!");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AGE_REQUIREMENT_NOT_MET"));

        assertThat(userRepository.findByEmail("young@example.com")).isEmpty();
        assertThat(tokenRepository.findAll()).isEmpty();
        assertThat(legalAcceptanceRepository.findAll()).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class)).isZero();
    }

    @Test
    void register_withoutLegalAcceptance_returns428WithoutCreatingAccount() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "johndoe", LocalDate.of(1995, 5, 15),
                "john@example.com", "Password123!");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.code").value("LEGAL_ACCEPTANCE_REQUIRED"));

        assertThat(userRepository.findByEmail("john@example.com")).isEmpty();
        assertThat(tokenRepository.findAll()).isEmpty();
        assertThat(legalAcceptanceRepository.findAll()).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class)).isZero();
    }

    @Test
    void authenticate_validCredentials_returnsTokenPair() throws Exception {
        saveUser("john@example.com", "John", "Doe");
        var request = new AuthenticationRequest("john@example.com", "Password123!");

        var result = mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String refreshToken = body.get("refreshToken").asText();
        assertThat(refreshToken).isNotBlank();
    }

    @Test
    void authenticate_wrongPassword_returns401() throws Exception {
        saveUser("john@example.com", "John", "Doe");
        var request = new AuthenticationRequest("john@example.com", "WrongPassword");

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticate_underageUser_returns403WithoutCreatingRefreshToken() throws Exception {
        var user = saveUser("underage-login@example.com", "Underage", "User");
        user.setBirthDate(LocalDate.now().minusYears(18).plusDays(1));
        userRepository.save(user);

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new AuthenticationRequest("underage-login@example.com", "Password123!"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AGE_REQUIREMENT_NOT_MET"));

        assertThat(refreshTokenRepository.findAll()).isEmpty();
    }

    @Test
    void authenticate_nonexistentEmail_returns401() throws Exception {
        var request = new AuthenticationRequest("nobody@example.com", "Password123!");

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshToken_validToken_returnsNewTokenPair() throws Exception {
        var rt = authenticateAndGetRefreshToken("john@example.com", "John", "Doe");
        var request = new RefreshTokenRequest(rt);

        var result = mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String newRefreshToken = body.get("refreshToken").asText();
        assertThat(newRefreshToken).isNotEqualTo(rt);
    }

    @Test
    void refreshToken_underageUser_returns403AndKeepsOriginalTokenPending() throws Exception {
        var refreshToken = authenticateAndGetRefreshToken("underage-refresh@example.com", "Underage", "Refresh");
        var user = userRepository.findByEmail("underage-refresh@example.com").orElseThrow();
        user.setBirthDate(LocalDate.now().minusYears(18).plusDays(1));
        userRepository.save(user);

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AGE_REQUIREMENT_NOT_MET"));

        var storedToken = refreshTokenRepository
                .findByTokenAndStatus(refreshToken, TokenStatus.PENDING).orElseThrow();
        assertThat(storedToken.getStatus()).isEqualTo(TokenStatus.PENDING);
        assertThat(refreshTokenRepository.findAll()).hasSize(1);
    }

    @Test
    void refreshToken_invalidToken_returns401() throws Exception {
        var request = new RefreshTokenRequest("invalid-token");

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"))
                .andExpect(jsonPath("$.message").value("Refresh token is invalid or expired"));
    }

    @Test
    void refreshToken_reusedToken_returns401() throws Exception {
        var rt = authenticateAndGetRefreshToken("john@example.com", "John", "Doe");

        var request = new RefreshTokenRequest(rt);
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"))
                .andExpect(jsonPath("$.message").value("Refresh token is invalid or expired"));
    }

    @Test
    void refreshToken_afterDeactivation_returns401() throws Exception {
        var refreshToken = authenticateAndGetRefreshToken("deactivated-refresh@example.com", "Deactivated", "Refresh");
        var user = userRepository.findByEmail("deactivated-refresh@example.com").orElseThrow();

        mockMvc.perform(post("/user/me/deactivate")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
    }

    @Test
    void logout_validToken_returns204() throws Exception {
        var rt = authenticateAndGetRefreshToken("john@example.com", "John", "Doe");
        var request = new RefreshTokenRequest(rt);

        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_invalidToken_returns401() throws Exception {
        var request = new RefreshTokenRequest("invalid-token");

        mockMvc.perform(post("/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void activateAccount_validToken_returns200() throws Exception {
        var request = registrationRequest("John", "Doe", "johndoe3", LocalDate.of(1995, 5, 15),
                "john@example.com", "Password123!");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isAccepted());

        var user = userRepository.findByEmail("john@example.com").orElseThrow();
        var token = tokenRepository.findByUserIdAndTypeAndStatus(
                        user.getId(), TokenType.ACTIVATION, TokenStatus.PENDING)
                .stream().findFirst().orElseThrow();

        mockMvc.perform(get("/auth/activate-account")
                        .param("token", token.getToken())
                        .param("email", "john@example.com"))
                .andExpect(status().isOk());

        var updated = userRepository.findByEmail("john@example.com").orElseThrow();
        assertThat(updated.isEnabled()).isTrue();
        assertThat(updated.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void authenticate_deactivatedUser_reactivatesAccount() throws Exception {
        var user = saveUser("deactivated@example.com", "Deactivated", "User");
        user.setAccountStatus(AccountStatus.DEACTIVATED);
        user.setEnabled(false);
        userRepository.save(user);

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new AuthenticationRequest(
                                "deactivated@example.com", "Password123!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());

        var reactivated = userRepository.findById(user.getId()).orElseThrow();
        assertThat(reactivated.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(reactivated.isEnabled()).isTrue();
    }

    @Test
    void activateAccount_invalidToken_returns400() throws Exception {
        mockMvc.perform(get("/auth/activate-account")
                        .param("token", "999999")
                        .param("email", "john@example.com"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void forgotPassword_validEmail_returns202() throws Exception {
        saveUser("john@example.com", "John", "Doe");
        var request = new ForgotPasswordRequest("john@example.com");

        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isAccepted());

        var user = userRepository.findByEmail("john@example.com").orElseThrow();
        var token = tokenRepository.findByUserIdAndTypeAndStatus(
                user.getId(), TokenType.PASSWORD_RESET, TokenStatus.PENDING);
        assertThat(token).isNotEmpty();
        assertThat(token.get(0).getType()).isEqualTo(TokenType.PASSWORD_RESET);
    }

    @Test
    void forgotPassword_nonExistentEmail_returns202() throws Exception {
        var request = new ForgotPasswordRequest("nobody@example.com");

        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isAccepted());
    }

    @Test
    void resetPassword_validToken_returns200() throws Exception {
        saveUser("john@example.com", "John", "Doe");
        var forgotRequest = new ForgotPasswordRequest("john@example.com");

        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(forgotRequest)))
                .andExpect(status().isAccepted());

        var user = userRepository.findByEmail("john@example.com").orElseThrow();
        var token = tokenRepository.findByUserIdAndTypeAndStatus(
                        user.getId(), TokenType.PASSWORD_RESET, TokenStatus.PENDING)
                .stream().findFirst().orElseThrow();

        var resetRequest = new PasswordResetRequest(token.getToken(), "NewStr0ng!Pass");

        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(resetRequest)))
                .andExpect(status().isOk());

        var updatedUser = userRepository.findByEmail("john@example.com").orElseThrow();
        assertThat(passwordEncoder.matches("NewStr0ng!Pass", updatedUser.getPassword())).isTrue();

        var usedToken = tokenRepository.findById(token.getId()).orElseThrow();
        assertThat(usedToken.getStatus()).isEqualTo(TokenStatus.USED);
    }

    @Test
    void resetPassword_invalidToken_returns400() throws Exception {
        var resetRequest = new PasswordResetRequest("999999", "NewStr0ng!Pass");

        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(resetRequest)))
                .andExpect(status().isBadRequest());
    }

    private String authenticateAndGetRefreshToken(String email, String firstName, String lastName) throws Exception {
        saveUser(email, firstName, lastName);
        var request = new AuthenticationRequest(email, "Password123!");

        var result = mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("refreshToken").asText();
    }

    private RegistrationRequest registrationRequest(
            String firstName,
            String lastName,
            String userName,
            LocalDate birthDate,
            String email,
            String password) {
        return new RegistrationRequest(firstName, lastName, userName, birthDate, email, password,
                currentLegalAcceptanceRequest());
    }
}
