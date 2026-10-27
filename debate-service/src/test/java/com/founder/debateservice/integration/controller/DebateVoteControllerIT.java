package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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
    void castVote_sameObserverConcurrently_keepsUniqueVoteAndSingleEvent() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (322, 'Concurrent Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (415, 322, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(322, "Concurrent Vote", "LIVE", "PUBLIC");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> castVoteWhenReady(ready, start));
            var second = executor.submit(() -> castVoteWhenReady(ready, start));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int firstStatus = first.get(10, TimeUnit.SECONDS);
            int secondStatus = second.get(10, TimeUnit.SECONDS);
            assertThat(firstStatus).isIn(200, 409);
            assertThat(secondStatus).isIn(200, 409);
            assertThat(firstStatus == 200 || secondStatus == 200).isTrue();
        }

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM votes WHERE debate_id = 322 AND voter_id = 2", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '322' AND payload_type LIKE '%VoteCastEvent%'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void castVote_racingCloseVote_persistsOnlyAllowedVoteTransition() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (323, 'Vote Close Race', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (416, 323, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(323, "Vote Close Race", "LIVE", "PUBLIC");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        int castStatus;
        int voteCount;

        try (var executor = Executors.newFixedThreadPool(2)) {
            var cast = executor.submit(() -> castVoteWhenReady(323, ready, start));
            var close = executor.submit(() -> closeVoteWhenReady(323, ready, start));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            castStatus = cast.get(10, TimeUnit.SECONDS);
            assertThat(castStatus).isIn(200, 403);
            assertThat(close.get(10, TimeUnit.SECONDS)).isEqualTo(200);

            voteCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM votes WHERE debate_id = 323", Integer.class);
            assertThat(voteCount).isEqualTo(castStatus == 200 ? 1 : 0);
        }

        var outcomeVoteCount = jdbcTemplate.queryForObject(
                "SELECT total_votes_cast FROM debate_outcomes WHERE debate_id = 323", Integer.class);
        assertThat(outcomeVoteCount).isBetween(0, voteCount);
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
                .andExpect(jsonPath("$.businessErrorCode").value(440));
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
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (303, 'Count Votes', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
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
        redisTemplate.opsForHash().increment("debate:votes:303", "FOR", 2);
        redisTemplate.opsForHash().increment("debate:votes:303", "AGAINST", 1);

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
    void castMvpVote_acceptedParticipant_returns200AndPersistsVote() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (319, 'MVP Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (409, 319, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (410, 319, 3, 'AGAINST', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(319, "MVP Vote", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/319/mvp-vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 3}"))
                .andExpect(status().isOk());

        var candidateId = jdbcTemplate.queryForObject(
                "SELECT candidate_id FROM mvp_votes WHERE debate_id = 319 AND voter_id = 2", Integer.class);
        assertThat(candidateId).isEqualTo(3);

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%MvpVoteCastEvent'",
                Integer.class);
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void closeVote_withMvpVote_shouldPersistRedisResultsToOutcomeJsonb() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (320, 'MVP Outcome', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (411, 320, 3, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO mvp_votes (vote_id, debate_id, voter_id, candidate_id, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (507, 320, 2, 3, NOW())
                """);
        redisTemplate.opsForHash().increment("debate:mvp-votes:320", "3", 5);
        seedMongoSession(320, "MVP Outcome", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/320/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var mvpVotes = jdbcTemplate.queryForObject(
                "SELECT mvp_votes::text FROM debate_outcomes WHERE debate_id = 320", String.class);
        assertThat(mvpVotes).contains("\"userId\": 3").contains("\"voteCount\": 5");

        var resultType = jdbcTemplate.queryForObject(
                "SELECT result_type FROM debate_outcomes WHERE debate_id = 320", String.class);
        assertThat(resultType).isEqualTo("NO_CONTEST");

        var totalVotes = jdbcTemplate.queryForObject(
                "SELECT total_votes_cast FROM debate_outcomes WHERE debate_id = 320", Integer.class);
        assertThat(totalVotes).isEqualTo(0);
    }

    @Test
    void castMvpVote_sameVoterConcurrently_keepsUniqueVoteAndSingleEvent() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (324, 'Concurrent MVP Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (417, 324, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (418, 324, 3, 'AGAINST', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(324, "Concurrent MVP Vote", "LIVE", "PUBLIC");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> castMvpVoteWhenReady(324, ready, start));
            var second = executor.submit(() -> castMvpVoteWhenReady(324, ready, start));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int firstStatus = first.get(10, TimeUnit.SECONDS);
            int secondStatus = second.get(10, TimeUnit.SECONDS);
            assertThat(firstStatus).isIn(200, 409);
            assertThat(secondStatus).isIn(200, 409);
            assertThat(firstStatus == 200 || secondStatus == 200).isTrue();
        }

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM mvp_votes WHERE debate_id = 324 AND voter_id = 2", Integer.class))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '324' AND payload_type LIKE '%MvpVoteCastEvent%'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void castMvpVote_changeCandidate_shouldUpdateExistingVote() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (321, 'MVP Change', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (412, 321, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (413, 321, 3, 'AGAINST', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (414, 321, 4, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(321, "MVP Change", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/321/mvp-vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 3}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/321/mvp-vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 4}"))
                .andExpect(status().isOk());

        var candidateId = jdbcTemplate.queryForObject(
                "SELECT candidate_id FROM mvp_votes WHERE debate_id = 321 AND voter_id = 2", Integer.class);
        assertThat(candidateId).isEqualTo(4);

        var voteCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM mvp_votes WHERE debate_id = 321 AND voter_id = 2", Integer.class);
        assertThat(voteCount).isEqualTo(1);

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%MvpVoteCastEvent'", Integer.class);
        assertThat(outboxCount).isEqualTo(2);
    }

    @Test
    void castMvpVote_selfCandidate_returns400() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (322, 'MVP Self Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (415, 322, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(322, "MVP Self Vote", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/322/mvp-vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(443));
    }

    @Test
    void castMvpVote_nonAcceptedCandidate_returns400() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (323, 'MVP Ineligible', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (416, 323, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (417, 323, 3, 'AGAINST', 'PARTICIPANT', 'INVITED', NOW())
                """);
        seedMongoSession(323, "MVP Ineligible", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/323/mvp-vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(444));
    }

    @Test
    void castMvpVote_withExistingTeamVote_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (324, 'Team and MVP Votes', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (418, 324, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (419, 324, 3, 'AGAINST', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (508, 324, 2, 'FOR', NOW())
                """);
        seedMongoSession(324, "Team and MVP Votes", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/324/mvp-vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 3}"))
                .andExpect(status().isOk());

        var mvpVoteCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM mvp_votes WHERE debate_id = 324", Integer.class);
        assertThat(mvpVoteCount).isEqualTo(1);

        var teamVoteCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM votes WHERE debate_id = 324", Integer.class);
        assertThat(teamVoteCount).isEqualTo(1);
    }

    @Test
    void castMvpVote_invalidCandidateId_returns400() throws Exception {
        mockMvc.perform(post("/debates/999/mvp-vote")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void castMvpVote_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates/999/mvp-vote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 2}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void votes_completedDebate_shouldReadOutcomeCounts() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (325, 'Completed Counts', 1, 'COMPLETED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'COMPLETED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_outcomes (outcome_id, debate_id, winning_side, result_type, total_votes_cast, for_votes, against_votes, decided_at, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (601, 325, 'FOR', 'WINNER', 9, 6, 3, NOW(), NOW())
                """);
        seedMongoSession(325, "Completed Counts", "COMPLETED", "PUBLIC");

        mockMvc.perform(get("/debates/325/votes")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.forVotes").value(6))
                .andExpect(jsonPath("$.againstVotes").value(3))
                .andExpect(jsonPath("$.totalVotes").value(9));
    }

    @Test
    void mvpVotes_completedDebate_shouldReadOutcomeResults() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (326, 'Completed MVP Results', 1, 'COMPLETED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'COMPLETED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_outcomes (outcome_id, debate_id, result_type, total_votes_cast, for_votes, against_votes, mvp_votes, decided_at, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (602, 326, 'NO_CONTEST', 0, 0, 0,
                        '[{"userId": 3, "userName": "jane", "profilePictureId": "picture-3", "voteCount": 5},
                          {"userId": 4, "userName": "john", "profilePictureId": null, "voteCount": 2}]'::jsonb,
                        NOW(), NOW())
                """);
        seedMongoSession(326, "Completed MVP Results", "COMPLETED", "PUBLIC");

        mockMvc.perform(get("/debates/326/mvp-votes")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(3))
                .andExpect(jsonPath("$[0].userName").value("jane"))
                .andExpect(jsonPath("$[0].voteCount").value(5))
                .andExpect(jsonPath("$[1].userId").value(4))
                .andExpect(jsonPath("$[1].voteCount").value(2));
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
        assertThat(voteStatus).isEqualTo("COMPLETED");

        var outcomeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_outcomes WHERE debate_id = 306", Integer.class);
        assertThat(outcomeCount).isEqualTo(1);
    }

    @Test
    void openVote_afterClose_shouldReturnError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (308, 'Reopen Vote', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        seedMongoSession(308, "Reopen Vote", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/308/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var voteStatus = jdbcTemplate.queryForObject(
                "SELECT vote_status FROM debates WHERE debate_id = 308", String.class);
        assertThat(voteStatus).isEqualTo("COMPLETED");

        mockMvc.perform(post("/debates/308/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(442));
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
                .andExpect(jsonPath("$.businessErrorCode").value(441));
    }

    @Test
    void openVote_notCreator_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (308, 'Open Auth', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        seedMongoSession(308, "Open Auth", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/308/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-User-Email", "other@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void closeVote_notCreator_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (309, 'Close Auth', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        seedMongoSession(309, "Close Auth", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/309/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-User-Email", "other@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void openVote_withDuration_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (350, 'Open With Duration', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        seedMongoSession(350, "Open With Duration", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/350/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"durationSeconds\": 60}"))
                .andExpect(status().isOk());

        var voteStatus = jdbcTemplate.queryForObject(
                "SELECT vote_status FROM debates WHERE debate_id = 350", String.class);
        assertThat(voteStatus).isEqualTo("OPEN");

        var voteEndsAt = jdbcTemplate.queryForObject(
                "SELECT vote_ends_at FROM debates WHERE debate_id = 350", java.sql.Timestamp.class);
        assertThat(voteEndsAt).isNotNull();
    }

    @Test
    void openVote_withZeroDuration_returns400() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (351, 'Zero Duration', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        seedMongoSession(351, "Zero Duration", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/351/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"durationSeconds\": 0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void openVote_nonLiveDebate_returnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (310, 'Draft Open', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        seedMongoSession(310, "Draft Open", "DRAFT", "PUBLIC");

        mockMvc.perform(post("/debates/310/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void closeVote_nonLiveDebate_returnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (311, 'Draft Close', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        seedMongoSession(311, "Draft Close", "DRAFT", "PUBLIC");

        mockMvc.perform(post("/debates/311/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void openVote_alreadyOpen_returnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (312, 'Already Open', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        seedMongoSession(312, "Already Open", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/312/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void closeVote_alreadyClosed_returnsError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (313, 'Already Closed', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        seedMongoSession(313, "Already Closed", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/313/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void closeVote_withWinnerFor_createsWinnerOutcome() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (314, 'Winner For', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (405, 314, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (406, 314, 3, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(314, "Winner For", "LIVE", "PUBLIC");
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (503, 314, 2, 'FOR', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (504, 314, 3, 'FOR', NOW())
                """);
        redisTemplate.opsForHash().increment("debate:votes:314", "FOR", 5);
        redisTemplate.opsForHash().increment("debate:votes:314", "AGAINST", 1);

        mockMvc.perform(post("/debates/314/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var resultType = jdbcTemplate.queryForObject(
                "SELECT result_type FROM debate_outcomes WHERE debate_id = 314", String.class);
        assertThat(resultType).isEqualTo("WINNER");

        var winningSide = jdbcTemplate.queryForObject(
                "SELECT winning_side FROM debate_outcomes WHERE debate_id = 314", String.class);
        assertThat(winningSide).isEqualTo("FOR");

        var forVotes = jdbcTemplate.queryForObject(
                "SELECT for_votes FROM debate_outcomes WHERE debate_id = 314", Integer.class);
        assertThat(forVotes).isEqualTo(5);

        var againstVotes = jdbcTemplate.queryForObject(
                "SELECT against_votes FROM debate_outcomes WHERE debate_id = 314", Integer.class);
        assertThat(againstVotes).isEqualTo(1);
    }

    @Test
    void closeVote_withEqualVotes_createsDrawOutcome() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (315, 'Draw Test', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (407, 315, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (408, 315, 3, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);
        seedMongoSession(315, "Draw Test", "LIVE", "PUBLIC");
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (505, 315, 2, 'FOR', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at)
                OVERRIDING SYSTEM VALUE
                VALUES (506, 315, 3, 'AGAINST', NOW())
                """);
        redisTemplate.opsForHash().increment("debate:votes:315", "FOR", 4);
        redisTemplate.opsForHash().increment("debate:votes:315", "AGAINST", 4);

        mockMvc.perform(post("/debates/315/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var resultType = jdbcTemplate.queryForObject(
                "SELECT result_type FROM debate_outcomes WHERE debate_id = 315", String.class);
        assertThat(resultType).isEqualTo("DRAW");

        var totalVotes = jdbcTemplate.queryForObject(
                "SELECT total_votes_cast FROM debate_outcomes WHERE debate_id = 315", Integer.class);
        assertThat(totalVotes).isEqualTo(8);
    }

    @Test
    void closeVote_withNoVotes_createsNoContestOutcome() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (316, 'No Contest', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        seedMongoSession(316, "No Contest", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/316/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var resultType = jdbcTemplate.queryForObject(
                "SELECT result_type FROM debate_outcomes WHERE debate_id = 316", String.class);
        assertThat(resultType).isEqualTo("NO_CONTEST");

        var totalVotes = jdbcTemplate.queryForObject(
                "SELECT total_votes_cast FROM debate_outcomes WHERE debate_id = 316", Integer.class);
        assertThat(totalVotes).isEqualTo(0);
    }

    @Test
    void openVote_shouldCreateOutboxEvent() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (317, 'Open Outbox', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'CLOSED', NOW())
                """);
        seedMongoSession(317, "Open Outbox", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/317/vote/open")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%VoteOpenedEvent'",
                Integer.class);
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void closeVote_shouldCreateOutboxEvent() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, vote_status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (318, 'Close Outbox', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 'OPEN', NOW())
                """);
        seedMongoSession(318, "Close Outbox", "LIVE", "PUBLIC");

        mockMvc.perform(post("/debates/318/vote/close")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%VoteClosedEvent'",
                Integer.class);
        assertThat(outboxCount).isEqualTo(1);
    }

    private int castVoteWhenReady(CountDownLatch ready, CountDownLatch start) throws Exception {
        return castVoteWhenReady(322, ready, start);
    }

    private int castVoteWhenReady(Integer debateId, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent vote start timed out");
        }
        return mockMvc.perform(post("/debates/{debateId}/vote", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andReturn().getResponse().getStatus();
    }

    private int closeVoteWhenReady(Integer debateId, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent vote close start timed out");
        }
        return mockMvc.perform(post("/debates/{debateId}/vote/close", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andReturn().getResponse().getStatus();
    }

    private int castMvpVoteWhenReady(Integer debateId, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent MVP vote start timed out");
        }
        return mockMvc.perform(post("/debates/{debateId}/mvp-vote", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateId\": 3}"))
                .andReturn().getResponse().getStatus();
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
