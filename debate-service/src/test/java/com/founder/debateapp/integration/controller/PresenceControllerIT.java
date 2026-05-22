package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.presence.HeartbeatRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PresenceControllerIT extends BaseIT {

    @Test
    void heartbeat_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/presence/heartbeat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new HeartbeatRequest(1))))
                .andExpect(status().isUnauthorized());
    }
}
