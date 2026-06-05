package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.user.UserProfileDocument;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InterParticipantControllerIT extends BaseIT {

    @Test
    void getParticipant_shouldReturn200_whenFound() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (100, 'Internal Test Debate', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'en', 2, NOW())
                """);

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (200, 100, 10, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);

        mongoTemplate.save(UserProfileDocument.builder()
                .userId(10)
                .firstName("Alice")
                .lastName("Smith")
                .userName("alice")
                .email("alice@test.com")
                .deleted(false)
                .build());

        mockMvc.perform(get("/internal/debates/100/participants/10")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "10")
                        .header("X-User-Email", "alice@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.side").value("FOR"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.user.userId").value(10));
    }

    @Test
    void getParticipant_shouldReturn404_whenNotFound() throws Exception {
        mockMvc.perform(get("/internal/debates/999/participants/99")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-User-Email", "nobody@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getParticipant_shouldReturn401_withoutGatewaySecret() throws Exception {
        mockMvc.perform(get("/internal/debates/100/participants/10")
                        .header("X-User-Id", "10")
                        .header("X-User-Email", "alice@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isUnauthorized());
    }
}
