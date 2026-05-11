package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.presence.HeartbeatRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PresenceControllerIT extends BaseIT {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Test
    void heartbeat_returns200() throws Exception {
        int userId = 2;

        mockMvc.perform(post("/presence/heartbeat")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new HeartbeatRequest(1))))
                .andExpect(status().isOk());

        assertThat(redisTemplate.hasKey("presence:user:" + userId)).isTrue();
    }

    @Test
    void heartbeat_nullDebateId_returns200() throws Exception {
        int userId = 2;

        mockMvc.perform(post("/presence/heartbeat")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void getOnlineUsers_returns200() throws Exception {
        int userId = 2;

        mockMvc.perform(post("/presence/heartbeat")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new HeartbeatRequest(1))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/presence/online")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());
    }

    @Test
    void heartbeat_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/presence/heartbeat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new HeartbeatRequest(1))))
                .andExpect(status().isUnauthorized());
    }
}
