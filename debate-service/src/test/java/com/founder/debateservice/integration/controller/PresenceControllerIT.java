package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.redis.CachedPresenceDocument;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import com.founder.debateservice.repository.redis.PresenceRedisRepository;
import com.founder.debateservice.repository.redis.UserProfileRedisRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PresenceControllerIT extends BaseIT {

    @Autowired
    private PresenceRedisRepository presenceRedisRepository;

    @Autowired
    private LiveDebateRedisRepository liveDebateRedisRepository;

    @Autowired
    private UserProfileRedisRepository userProfileRedisRepository;

    @BeforeEach
    void cleanRedis() {
        presenceRedisRepository.deleteAll();
        liveDebateRedisRepository.deleteAll();
        userProfileRedisRepository.deleteAll();
    }

    @Test
    void getOnlineUsers_Returns200_WithEnrichedData() throws Exception {
        presenceRedisRepository.save(CachedPresenceDocument.builder()
                .userId(1).status("ONLINE").lastSeen(Instant.now()).currentDebate(100).build());
        userProfileRedisRepository.save(CachedUserProfileDocument.builder()
                .userId(1).firstName("John").lastName("Doe").username("johndoe").build());
        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(100).title("Debate One").status("LIVE").build());

        mockMvc.perform(get("/presence/online")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(1))
                .andExpect(jsonPath("$[0].firstName").value("John"))
                .andExpect(jsonPath("$[0].lastName").value("Doe"))
                .andExpect(jsonPath("$[0].userName").value("johndoe"))
                .andExpect(jsonPath("$[0].debateId").value(100))
                .andExpect(jsonPath("$[0].debateTitle").value("Debate One"));
    }

    @Test
    void getOnlineUsers_Returns200_EmptyList() throws Exception {
        mockMvc.perform(get("/presence/online")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
