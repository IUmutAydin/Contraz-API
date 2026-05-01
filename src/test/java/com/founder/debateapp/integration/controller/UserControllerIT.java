package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.user.*;
import com.founder.debateapp.entity.user.Token;
import com.founder.debateapp.entity.user.TokenStatus;
import com.founder.debateapp.entity.user.TokenType;
import com.founder.debateapp.repository.user.TokenRepository;
import com.founder.debateapp.repository.user.UserProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerIT extends BaseIT {

    @Autowired TokenRepository tokenRepository;
    @Autowired UserProfileRepository userProfileRepository;

    @Test
    void getProfile_returnsUserInfo() throws Exception {
        var user = saveUser();

        mockMvc.perform(get("/user/me")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    void getProfile_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/user/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateProfile_withValidRequest_returns200() throws Exception {
        var user = saveUser();
        var request = new UserUpdateRequest("Updated", "Name", "updated_user", LocalDate.of(1990, 5, 15));

        mockMvc.perform(put("/user/me")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Updated"))
                .andExpect(jsonPath("$.userName").value("updated_user"));
    }

    @Test
    void patchProfile_withPartialRequest_returns200() throws Exception {
        var user = saveUser();
        var request = new UserPatchRequest("Patched", null, null, null);

        mockMvc.perform(patch("/user/me")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Patched"))
                .andExpect(jsonPath("$.lastName").value("User"));
    }

    @Test
    void deleteAccount_softDelete_returns204() throws Exception {
        var user = saveUser();
        var request = new DeleteAccountRequest("Password123");

        mockMvc.perform(delete("/user/me")
                        .header("Authorization", authToken(user))
                        .param("permanent", "false")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNoContent());

        var deleted = userRepository.findByEmail("test@example.com").orElseThrow();
        assertThat(deleted.isDeleted()).isTrue();
    }

    @Test
    void getUserProfile_returnsProfileInfo() throws Exception {
        var user = saveUser();

        mockMvc.perform(get("/user/me/profile")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()));
    }

    @Test
    void updateUserProfile_returns200() throws Exception {
        var user = saveUser();
        var request = new UserProfileUpdateRequest("Hello bio", "MIT", null, "Istanbul");

        mockMvc.perform(put("/user/me/profile")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Hello bio"))
                .andExpect(jsonPath("$.education").value("MIT"));
    }

    @Test
    void patchUserProfile_partialUpdate_returns200() throws Exception {
        var user = saveUser();
        var updateRequest = new UserProfileUpdateRequest("Initial bio", null, null, null);
        mockMvc.perform(put("/user/me/profile")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(updateRequest)))
                .andExpect(status().isOk());

        var patchRequest = new UserProfilePatchRequest("Patched bio", null, null, null);
        mockMvc.perform(patch("/user/me/profile")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(patchRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Patched bio"));
    }

    @Test
    void requestEmailChange_withCorrectPassword_returns200() throws Exception {
        var user = saveUser();
        var request = new EmailChangeRequest("Password123");

        mockMvc.perform(post("/user/me/change-email")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());

        var token = tokenRepository.findByUserIdAndStatus(user.getId(), TokenStatus.PENDING);
        assertThat(token).isPresent();
    }

    @Test
    void requestEmailChange_withWrongPassword_returns400() throws Exception {
        var user = saveUser();
        var request = new EmailChangeRequest("WrongPassword");

        mockMvc.perform(post("/user/me/change-email")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void confirmPasswordChange_withValidCode_returns200() throws Exception {
        var user = saveUser();
        var code = "123456";
        tokenRepository.save(Token.builder()
                .token(code)
                .type(TokenType.PASSWORD_CHANGE)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build());

        var request = new PasswordChangeConfirmRequest(code, "NewPassword456");

        mockMvc.perform(post("/user/me/confirm-password")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());
    }
}
