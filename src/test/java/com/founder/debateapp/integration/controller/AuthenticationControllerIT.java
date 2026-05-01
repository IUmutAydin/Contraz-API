package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.auth.AuthenticationRequest;
import com.founder.debateapp.dto.request.auth.RegistrationRequest;
import com.founder.debateapp.entity.user.TokenStatus;
import com.founder.debateapp.repository.user.TokenRepository;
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

    @Autowired TokenRepository tokenRepository;

    @Test
    void register_withValidRequest_returns202() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "johndoe",
                "john@example.com", "Password123", LocalDate.of(1995, 1, 1));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isAccepted());

        var user = userRepository.findByEmail("john@example.com");
        assertThat(user).isPresent();
        assertThat(user.get().isEnabled()).isFalse();
        assertThat(user.get().getFirstName()).isEqualTo("John");

        var token = tokenRepository.findByUserIdAndStatus(user.get().getId(), TokenStatus.PENDING);
        assertThat(token).isPresent();
    }

    @Test
    void register_withDuplicateEmail_returns400() throws Exception {
        saveUser("john@example.com", "John", "Doe", "john1");
        var request = new RegistrationRequest("Jane", "Doe", "janedoe",
                "john@example.com", "Password456", LocalDate.of(1995, 1, 1));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Email is already registered"));
    }

    @Test
    void register_withDuplicateUsername_returns400() throws Exception {
        saveUser("john@example.com", "John", "Doe", "johndoe");
        var request = new RegistrationRequest("Jane", "Doe", "johndoe",
                "jane@example.com", "Password456", LocalDate.of(1995, 1, 1));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Username is already taken"));
    }

    @Test
    void register_withInvalidEmail_returnsBadRequest() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "johndoe",
                "not-an-email", "Password123", LocalDate.of(1995, 1, 1));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate_withValidCredentials_returns200() throws Exception {
        saveUser("john@example.com", "John", "Doe", "johndoe");
        var request = new AuthenticationRequest("john@example.com", "Password123");

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void authenticate_withWrongPassword_returns401() throws Exception {
        saveUser("john@example.com", "John", "Doe", "johndoe");
        var request = new AuthenticationRequest("john@example.com", "WrongPassword");

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticate_withNonexistentEmail_returns401() throws Exception {
        var request = new AuthenticationRequest("nobody@example.com", "Password123");

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void activateAccount_withValidToken_returns200() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "johndoe",
                "john@example.com", "Password123", LocalDate.of(1995, 1, 1));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isAccepted());

        var user = userRepository.findByEmail("john@example.com").orElseThrow();
        var token = tokenRepository.findByUserIdAndStatus(user.getId(), TokenStatus.PENDING).orElseThrow();

        mockMvc.perform(get("/auth/activate-account")
                        .param("token", token.getToken()))
                .andExpect(status().isOk());

        var updated = userRepository.findByEmail("john@example.com").orElseThrow();
        assertThat(updated.isEnabled()).isTrue();
    }

    @Test
    void activateAccount_withInvalidToken_returns400() throws Exception {
        mockMvc.perform(get("/auth/activate-account")
                        .param("token", "999999"))
                .andExpect(status().isBadRequest());
    }
}
