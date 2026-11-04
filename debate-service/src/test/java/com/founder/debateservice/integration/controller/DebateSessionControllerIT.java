package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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

        var resultType = jdbcTemplate.queryForObject(
                "SELECT result_type FROM debate_outcomes WHERE debate_id = 501", String.class);
        assertThat(resultType).isEqualTo("NO_CONTEST");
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
    void cancel_scheduledDebate_creator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (501, 'Scheduled Test', 1, 'SCHEDULED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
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

        var outcomeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 501", Integer.class);
        assertThat(outcomeCount).isEqualTo(0);

        var voteStatus = jdbcTemplate.queryForObject(
                "SELECT vote_status FROM debates WHERE debate_id = 501", String.class);
        assertThat(voteStatus).isEqualTo("CLOSED");
    }

    @Test
    void cancel_liveDebate_returns400() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (503, 'Live Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);

        mockMvc.perform(post("/debates/503/cancel")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest());

        var newStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM debates WHERE debate_id = 503", String.class);
        assertThat(newStatus).isEqualTo("LIVE");
    }

    @Test
    void end_whileVotingOpen_closesVoteAndCompletesDebate() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (520, 'Open Vote Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        redisTemplate.opsForHash().increment("debate:votes:520", "FOR", 2);
        redisTemplate.opsForHash().increment("debate:votes:520", "AGAINST", 1);

        mockMvc.perform(post("/debates/520/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var debateState = jdbcTemplate.queryForMap(
                "SELECT status, vote_status FROM debates WHERE debate_id = 520");
        assertThat(debateState.get("status")).isEqualTo("COMPLETED");
        assertThat(debateState.get("vote_status")).isEqualTo("COMPLETED");

        var outcome = jdbcTemplate.queryForMap("""
                SELECT result_type, winning_side, for_votes, against_votes, total_votes_cast
                FROM debate_outcomes WHERE debate_id = 520
                """);
        assertThat(outcome.get("result_type")).isEqualTo("WINNER");
        assertThat(outcome.get("winning_side")).isEqualTo("FOR");
        assertThat(outcome.get("for_votes")).isEqualTo(2);
        assertThat(outcome.get("against_votes")).isEqualTo(1);
        assertThat(outcome.get("total_votes_cast")).isEqualTo(3);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 520", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '520' AND payload_type LIKE '%VoteClosedEvent%'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '520' AND payload_type LIKE '%DebateCompletedEvent%'",
                Integer.class)).isEqualTo(1);

        var voteClosedAt = jdbcTemplate.queryForObject(
                "SELECT created_at FROM outbox_events WHERE aggregateid = '520' AND payload_type LIKE '%VoteClosedEvent%'",
                java.sql.Timestamp.class);
        var debateCompletedAt = jdbcTemplate.queryForObject(
                "SELECT created_at FROM outbox_events WHERE aggregateid = '520' AND payload_type LIKE '%DebateCompletedEvent%'",
                java.sql.Timestamp.class);
        assertThat(voteClosedAt).isBefore(debateCompletedAt);
    }

    @Test
    void end_whileVotingOpen_withoutRedisSnapshot_fallsBackToPostgres() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (521, 'Fallback Vote Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (521, 521, 2, 'FOR', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (522, 521, 3, 'AGAINST', NOW())
                """);
        redisTemplate.delete("debate:votes:521");

        mockMvc.perform(post("/debates/521/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var outcome = jdbcTemplate.queryForMap("""
                SELECT result_type, winning_side, for_votes, against_votes, total_votes_cast
                FROM debate_outcomes WHERE debate_id = 521
                """);
        assertThat(outcome.get("result_type")).isEqualTo("DRAW");
        assertThat(outcome.get("winning_side")).isNull();
        assertThat(outcome.get("for_votes")).isEqualTo(1);
        assertThat(outcome.get("against_votes")).isEqualTo(1);
        assertThat(outcome.get("total_votes_cast")).isEqualTo(2);
    }

    @Test
    void end_twice_secondReturnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (522, 'Double End Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);

        mockMvc.perform(post("/debates/522/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/522/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 522", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '522' AND payload_type LIKE '%DebateCompletedEvent%'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '522' AND payload_type LIKE '%VoteClosedEvent%'",
                Integer.class)).isZero();
    }

    @Test
    void end_thenCloseVote_fails() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (523, 'End Then Close', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        redisTemplate.delete("debate:votes:523");

        mockMvc.perform(post("/debates/523/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/523/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(401));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '523' AND payload_type LIKE '%VoteClosedEvent%'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void cancel_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates/501/cancel"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void end_afterVoteClose_doesNotCreateDuplicateOutcome() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (502, 'End After Close', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (503, 502, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(502, "End After Close", "LIVE");
        seedMongoParticipantDocument(502);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (510, 502, 2, 'FOR', NOW())
                """);
        redisTemplate.opsForHash().increment("debate:votes:502", "FOR", 1);

        mockMvc.perform(post("/debates/502/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var outcomeCountAfterClose = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 502", Integer.class);
        assertThat(outcomeCountAfterClose).isEqualTo(1);

        var resultTypeAfterClose = jdbcTemplate.queryForObject(
                "SELECT result_type FROM debate_outcomes WHERE debate_id = 502", String.class);
        assertThat(resultTypeAfterClose).isEqualTo("WINNER");

        mockMvc.perform(post("/debates/502/end")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var outcomeCountAfterEnd = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 502", Integer.class);
        assertThat(outcomeCountAfterEnd).isEqualTo(1);

        var resultTypeAfterEnd = jdbcTemplate.queryForObject(
                "SELECT result_type FROM debate_outcomes WHERE debate_id = 502", String.class);
        assertThat(resultTypeAfterEnd).isEqualTo("WINNER");

        var newStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM debates WHERE debate_id = 502", String.class);
        assertThat(newStatus).isEqualTo("COMPLETED");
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
