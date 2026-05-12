package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateSessionControllerIT extends BaseIT {

    @Test
    void start_draftDebate_creator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (500, 'Session Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(500, "Session Test", "DRAFT");

        mockMvc.perform(post("/debates/500/start")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var newStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM debates WHERE debate_id = 500", String.class);
        assertThat(newStatus).isEqualTo("LIVE");
    }

    @Test
    void start_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates/500/start"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void start_notCreator_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (500, 'Session Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);

        mockMvc.perform(post("/debates/500/start")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-User-Email", "other@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void start_alreadyLive_returns400() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (501, 'Live Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);

        mockMvc.perform(post("/debates/501/start")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void end_liveDebate_creator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (501, 'Live Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (501, 501, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (502, 501, 3, 'AGAINST', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (1, 501, 10, 'FOR', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (2, 501, 11, 'AGAINST', NOW())
                """);
        seedMongoSession(501, "Live Test", "LIVE");
        seedMongoParticipantDocument(501);

        mockMvc.perform(post("/debates/501/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var newStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM debates WHERE debate_id = 501", String.class);
        assertThat(newStatus).isEqualTo("COMPLETED");

        var outcomeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 501", Integer.class);
        assertThat(outcomeCount).isEqualTo(1);
    }

    @Test
    void end_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates/501/end"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void end_notLive_returns400() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (500, 'Session Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);

        mockMvc.perform(post("/debates/500/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancel_liveDebate_creator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (501, 'Live Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);

        mockMvc.perform(post("/debates/501/cancel")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var newStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM debates WHERE debate_id = 501", String.class);
        assertThat(newStatus).isEqualTo("CANCELLED");
    }

    @Test
    void cancel_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates/501/cancel"))
                .andExpect(status().isUnauthorized());
    }

    private void seedMongoSession(Integer debateId, String title, String status) {
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title(title)
                .status(status)
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(2)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").build())
                .tags(List.of())
                .deleted(false)
                .build());
    }

    private void seedMongoParticipantDocument(Integer debateId) {
        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(
                        ParticipantItem.builder()
                                .participantId(501)
                                .user(UserEmbed.builder().userId(2).build())
                                .side("FOR")
                                .role("PARTICIPANT")
                                .status("ACCEPTED")
                                .build(),
                        ParticipantItem.builder()
                                .participantId(502)
                                .user(UserEmbed.builder().userId(3).build())
                                .side("AGAINST")
                                .role("PARTICIPANT")
                                .status("ACCEPTED")
                                .build()
                )).build());
    }
}
