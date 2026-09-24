package com.founder.userservice.integration.controller.moderation;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.moderation.ModerationContentActionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ModerationControllerIT extends BaseIT {

    @Test
    void reportList_nonAdmin_returnsForbidden() throws Exception {
        var user = saveUser("moderation-user@example.com", "Moderation", "User");

        mockMvc.perform(authenticated(get("/admin/moderation/reports"), user, "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reportList_admin_returnsOk() throws Exception {
        var user = saveUser("moderation-admin@example.com", "Moderation", "Admin");

        mockMvc.perform(authenticated(get("/admin/moderation/reports"), user, "ADMIN"))
                .andExpect(status().isOk());
    }

    @Test
    void reportList_moderator_returnsOk() throws Exception {
        var user = saveUser("moderation-moderator@example.com", "Moderation", "Moderator");

        mockMvc.perform(authenticated(get("/admin/moderation/reports"), user, "MODERATOR"))
                .andExpect(status().isOk());
    }

    @Test
    void contentAction_nonAdmin_returnsForbidden() throws Exception {
        var user = saveUser("moderation-content@example.com", "Moderation", "Content");
        var request = new ModerationContentActionRequest("HARASSMENT", "Remove");

        mockMvc.perform(authenticated(post("/admin/moderation/reports/{reportId}/content-action", 1), user, "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unban_nonAdmin_returnsForbidden() throws Exception {
        var user = saveUser("moderation-unban@example.com", "Moderation", "Unban");

        mockMvc.perform(authenticated(post("/admin/moderation/users/{userId}/unban", 1), user, "USER"))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder authenticated(
            MockHttpServletRequestBuilder request,
            com.founder.userservice.entity.user.User user,
            String role) {
        return request
                .header("X-Gateway-Secret", "test-gateway-secret")
                .header("X-User-Id", user.getId().toString())
                .header("X-User-Email", user.getEmail())
                .header("X-User-Roles", role);
    }
}
