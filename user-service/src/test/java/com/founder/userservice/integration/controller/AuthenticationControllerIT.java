package com.founder.userservice.integration.controller;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.AuthenticationRequest;
import com.founder.userservice.dto.request.RegistrationRequest;
import com.founder.userservice.entity.user.TokenStatus;
import com.founder.userservice.repository.user.TokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthenticationControllerIT extends BaseIT {

    @Autowired
    TokenRepository tokenRepository;

    @Test
    void register_validRequest_returns202() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "john@example.com", "Password123");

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
    void register_duplicateEmail_returns409() throws Exception {
        saveUser("john@example.com", "John", "Doe");
        var request = new RegistrationRequest("Jane", "Doe", "john@example.com", "Password456");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Email is already registered"));
    }

    @Test
    void register_invalidEmail_returns400() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "not-an-email", "Password123");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate_validCredentials_returns200() throws Exception {
        saveUser("john@example.com", "John", "Doe");
        var request = new AuthenticationRequest("john@example.com", "Password123");

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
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
    void authenticate_nonexistentEmail_returns401() throws Exception {
        var request = new AuthenticationRequest("nobody@example.com", "Password123");

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void activateAccount_validToken_returns200() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "john@example.com", "Password123");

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
    void activateAccount_invalidToken_returns400() throws Exception {
        mockMvc.perform(get("/auth/activate-account")
                        .param("token", "999999"))
                .andExpect(status().isBadRequest());
    }
}
