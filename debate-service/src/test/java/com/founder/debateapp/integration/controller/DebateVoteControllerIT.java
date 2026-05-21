package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DebateVoteControllerIT extends BaseIT {

    @Test
    void castVote_liveDebate_observerVoter_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (300, 'Vote Live', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (400, 300, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(300, "Vote Live", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/300/vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isOk());

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%VoteCastEvent'",
                Integer.class);
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void castVote_nonObserver_returnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (301, 'Vote Error', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (401, 301, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(301, "Vote Error", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/301/vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(415));
    }

    @Test
    void castVote_notLive_returnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (302, 'Draft Vote', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(302, "Draft Vote", "DRAFT", "PUBLIC");

        mockMvc.perform(post("/debates/302/vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(401));
    }

    @Test
    void votes_returnsCounts() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (303, 'Count Votes', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(303, "Count Votes", "LIVE", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (500, 303, 3, 'FOR', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (501, 303, 4, 'FOR', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (502, 303, 5, 'AGAINST', NOW())
                """);

        mockMvc.perform(get("/debates/303/votes")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forVotes").value(2))
                .andExpect(jsonPath("$.againstVotes").value(1))
                .andExpect(jsonPath("$.totalVotes").value(3));
    }

    @Test
    void castVote_changeVote_shouldUpdateSide() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (304, 'Change Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (402, 304, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(304, "Change Vote", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/304/vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/304/vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"AGAINST\"}"))
                .andExpect(status().isOk());

        var side = jdbcTemplate.queryForObject(
                "SELECT side FROM votes WHERE debate_id = 304 AND voter_id = 2",
                String.class);
        assertThat(side).isEqualTo("AGAINST");

        var count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM votes WHERE debate_id = 304 AND voter_id = 2",
                Integer.class);
        assertThat(count).isEqualTo(1);
    }

    @Test
    void castVote_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates/303/vote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void openVote_liveDebate_creator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (305, 'Open Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        seedMongoSession(305, "Open Vote", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/305/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var voteStatus = jdbcTemplate.queryForObject(
                "SELECT vote_status FROM debates WHERE debate_id = 305", String.class);
        assertThat(voteStatus).isEqualTo("OPEN");
    }

    @Test
    void closeVote_liveDebate_creator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (306, 'Close Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (403, 306, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(306, "Close Vote", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/306/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var voteStatus = jdbcTemplate.queryForObject(
                "SELECT vote_status FROM debates WHERE debate_id = 306", String.class);
        assertThat(voteStatus).isEqualTo("CLOSED");

        var outcomeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 306", Integer.class);
        assertThat(outcomeCount).isEqualTo(1);
    }

    @Test
    void castVote_votingNotOpen_returnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (307, 'Vote Closed', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (404, 307, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(307, "Vote Closed", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/307/vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(418));
    }

    private void seedMongoSession(Integer debateId, String title, String status, String visibility) {
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title(title)
                .status(status)
                .format("ONE_VS_ONE")
                .visibility(visibility)
                .language("tr")
                .maxParticipants(2)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build());
    }
}
