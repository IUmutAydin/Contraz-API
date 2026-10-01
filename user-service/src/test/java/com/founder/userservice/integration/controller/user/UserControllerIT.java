package com.founder.userservice.integration.controller.user;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.user.*;
import com.founder.userservice.entity.authentication.Token;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.authentication.TokenType;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.repository.authentication.TokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerIT extends BaseIT {

    @Autowired
    TokenRepository tokenRepository;

    @Test
    void getUserInfo_returns200() throws Exception {
        var user = saveUser();

        mockMvc.perform(get("/user/me")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    void getUserInfo_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/user/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminRoles_canBeGrantedAndRevoked() throws Exception {
        var admin = saveUser("admin@example.com", "Admin", "User");
        var target = saveUser("target@example.com", "Target", "User");
        var userRole = roleRepository.findByName("USER").orElseThrow();
        var adminRole = roleRepository.findByName("ADMIN").orElseThrow();
        var moderatorRole = roleRepository.findByName("MODERATOR").orElseThrow();
        admin.setRoles(List.of(userRole, adminRole));
        userRepository.save(admin);

        mockMvc.perform(put("/admin/users/{userId}/roles/moderator", target.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", admin.getId().toString())
                        .header("X-User-Email", admin.getEmail())
                        .header("X-User-Roles", "ADMIN"))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_role WHERE user_id = ? AND role_id = ?",
                Integer.class, target.getId(), moderatorRole.getId())).isEqualTo(1);

        mockMvc.perform(delete("/admin/users/{userId}/roles/moderator", target.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", admin.getId().toString())
                        .header("X-User-Email", admin.getEmail())
                        .header("X-User-Roles", "MODERATOR"))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_role WHERE user_id = ? AND role_id = ?",
                Integer.class, target.getId(), moderatorRole.getId())).isEqualTo(0);

        mockMvc.perform(put("/admin/users/{userId}/roles/admin", target.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", admin.getId().toString())
                        .header("X-User-Email", admin.getEmail())
                        .header("X-User-Roles", "ADMIN"))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_role WHERE user_id = ? AND role_id = ?",
                Integer.class, target.getId(), adminRole.getId())).isEqualTo(1);
    }

    @Test
    void moderatorRoleAssignment_nonAdmin_returnsForbidden() throws Exception {
        var user = saveUser();

        mockMvc.perform(put("/admin/users/{userId}/roles/moderator", user.getId())
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateUser_returns200() throws Exception {
        var user = saveUser();
        var request = new UserUpdateRequest("Updated", "Name", "updated_user", LocalDate.of(1990, 5, 15), "updated@example.com");

        mockMvc.perform(put("/user/me")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Updated"));
    }

    @Test
    void patchUser_returns200() throws Exception {
        var user = saveUser();
        var request = new UserPatchRequest("Patched", null, null, null);

        mockMvc.perform(patch("/user/me")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Patched"))
                .andExpect(jsonPath("$.lastName").value("User"));
    }

    @Test
    void deactivate_deactivatesAccount_returns204() throws Exception {
        var user = saveUser();
   
        mockMvc.perform(post("/user/me/deactivate")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        var deactivated = userRepository.findByEmail("test@example.com").orElseThrow();
        assertThat(deactivated.getAccountStatus()).isEqualTo(AccountStatus.DEACTIVATED);
    }

    @Test
    void deleteAccount_removesUser_returns204() throws Exception {
        var user = saveUser("delete@example.com", "Delete", "User");
        var request = new DeleteAccountRequest("Password123!");

        mockMvc.perform(delete("/user/me")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNoContent());

        assertThat(userRepository.findById(user.getId())).isEmpty();
    }

    @Test
    void changeEmail_returns200() throws Exception {
        var user = saveUser();
        var request = new EmailChangeRequest("new@example.com", "Password123!");

        mockMvc.perform(post("/user/me/change-email")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isAccepted());

        var token = tokenRepository.findByUserIdAndTypeAndStatus(
                user.getId(), TokenType.EMAIL_CHANGE, TokenStatus.PENDING);
        assertThat(token).isNotEmpty();
        assertThat(token.get(0).getType()).isEqualTo(TokenType.EMAIL_CHANGE);
    }

    @Test
    void changeEmail_wrongPassword_returns400() throws Exception {
        var user = saveUser();
        var request = new EmailChangeRequest("new@example.com", "WrongPassword");

        mockMvc.perform(post("/user/me/change-email")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void confirmPasswordChange_validToken_returns200() throws Exception {
        var user = saveUser();
        var code = "123456";
        tokenRepository.save(Token.builder()
                .token(code)
                .type(TokenType.PASSWORD_RESET)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build());

        var request = new PasswordChangeConfirmRequest(code, "NewPassword456!");

        mockMvc.perform(post("/user/me/confirm-password")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());
    }
}
