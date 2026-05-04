package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.presence.HeartbeatRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PresenceControllerIT extends BaseIT {

    @Test
    void heartbeat_authenticatedUser_returns200() throws Exception {
        // Given
        var user = saveUser();

        // When
        mockMvc.perform(post("/presence/heartbeat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                // Then
                .andExpect(status().isOk());
    }

    @Test
    void heartbeat_withDebateId_returns200() throws Exception {
        // Given
        var user = saveUser();
        var request = new HeartbeatRequest(42);

        // When
        mockMvc.perform(post("/presence/heartbeat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                // Then
                .andExpect(status().isOk());
    }

    @Test
    void heartbeat_withoutRequestBody_returns200() throws Exception {
        // Given
        var user = saveUser();

        // When
        mockMvc.perform(post("/presence/heartbeat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""))
                // Then
                .andExpect(status().isOk());
    }

    @Test
    void heartbeat_noAuth_returns401() throws Exception {
        // Given
        // When
        mockMvc.perform(post("/presence/heartbeat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                // Then
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getOnlineUsers_afterHeartbeat_returnsUserId() throws Exception {
        // Given
        var user = saveUser();
        mockMvc.perform(post("/presence/heartbeat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        // When
        mockMvc.perform(get("/presence/online")
                        .header("Authorization", authToken(user)))
                // Then
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0]").value(user.getId().toString()));
    }

    @Test
    void getOnlineUsers_multipleUsers_returnsAllUserIds() throws Exception {
        // Given
        var user1 = saveUser("user1@test.com", "User", "One", "userone");
        var user2 = saveUser("user2@test.com", "User", "Two", "usertwo");
        mockMvc.perform(post("/presence/heartbeat")
                        .header("Authorization", authToken(user1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/presence/heartbeat")
                        .header("Authorization", authToken(user2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        // When
        mockMvc.perform(get("/presence/online")
                        .header("Authorization", authToken(user1)))
                // Then
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getOnlineUsers_withoutHeartbeat_returnsEmpty() throws Exception {
        // Given
        var user = saveUser();

        // When
        mockMvc.perform(get("/presence/online")
                        .header("Authorization", authToken(user)))
                // Then
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getOnlineUsers_noAuth_returns401() throws Exception {
        // Given
        // When
        mockMvc.perform(get("/presence/online"))
                // Then
                .andExpect(status().isUnauthorized());
    }
}
