package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.social.BlockRelationDocument;
import com.founder.debateservice.document.user.UserProfileDocument;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DebateParticipantControllerIT extends BaseIT {

    @Test
    void currentParticipant_pgRecordWithoutMongoOrRedisSeed_returns200WithContext() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (120, 'Current Participant', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (220, 120, 2, 'FOR', 'MODERATOR', 'INVITED', NOW())
                """);

        mockMvc.perform(get("/debates/120/participants/me")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVITED"))
                .andExpect(jsonPath("$.role").value("MODERATOR"))
                .andExpect(jsonPath("$.side").value("FOR"));
    }

    @Test
    void currentParticipant_activeDebateWithoutRecord_returns204() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (121, 'No Participant', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);

        mockMvc.perform(get("/debates/121/participants/me")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
    }

    @Test
    void currentParticipant_missingDebate_returns404() throws Exception {
        mockMvc.perform(get("/debates/122/participants/me")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void currentParticipant_deletedDebate_returns404() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, deleted, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (123, 'Deleted Debate', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, true, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (221, 123, 2, 'OBSERVER', 'PARTICIPANT', 'LEFT', NOW())
                """);

        mockMvc.perform(get("/debates/123/participants/me")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void join_publicDebate_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (100, 'Join Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(100, "Join Test", "DRAFT", "PUBLIC");

        mockMvc.perform(post("/debates/100/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.side").value("OBSERVER"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"));

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%ParticipantJoinedEvent'",
                Integer.class);
        assertThat(outboxCount).isEqualTo(1);

        mockMvc.perform(post("/debates/100/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.side").value("OBSERVER"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%ParticipantJoinedEvent'",
                Integer.class)).isEqualTo(outboxCount);
    }

    @Test
    void join_inviteOnlyDebate_returnsJoinRequested() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (101, 'Invite Only', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        seedMongoSession(101, "Invite Only", "DRAFT", "INVITE_ONLY");

        mockMvc.perform(post("/debates/101/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("JOIN_REQUESTED"))
                .andExpect(jsonPath("$.side").value("OBSERVER"));

        var requestEventCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '101' AND payload_type LIKE '%ParticipantJoinRequestedEvent%'",
                Integer.class);

        mockMvc.perform(post("/debates/101/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("JOIN_REQUESTED"))
                .andExpect(jsonPath("$.side").value("OBSERVER"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '101' AND payload_type LIKE '%ParticipantJoinRequestedEvent%'",
                Integer.class)).isEqualTo(requestEventCount);
    }

    @Test
    void invite_byCreator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (102, 'Invite Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(102, "Invite Test", "DRAFT", "PUBLIC");

        mockMvc.perform(post("/debates/102/invite")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVITED"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"));
    }

    @Test
    void searchInviteCandidates_excludesEveryParticipantExceptLeft() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (951, 'Invite Search', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(951, "Invite Search", "DRAFT", "PUBLIC");
        saveInviteCandidateProfile(10, "invite-unjoined");
        saveInviteCandidateProfile(11, "invite-left");
        saveInviteCandidateProfile(12, "invite-requested");
        saveInviteCandidateProfile(13, "invite-invited");
        saveInviteCandidateProfile(14, "invite-accepted");
        saveInviteCandidateProfile(15, "invite-declined");
        saveInviteCandidateProfile(16, "invite-kicked");
        saveInviteCandidateProfile(17, "invite-blocked");
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (9511, 951, 11, 'OBSERVER', 'PARTICIPANT', 'LEFT', NOW()),
                       (9512, 951, 12, 'OBSERVER', 'PARTICIPANT', 'JOIN_REQUESTED', NOW()),
                       (9513, 951, 13, 'OBSERVER', 'PARTICIPANT', 'INVITED', NOW()),
                       (9514, 951, 14, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (9515, 951, 15, 'OBSERVER', 'PARTICIPANT', 'DECLINED', NOW()),
                       (9516, 951, 16, 'OBSERVER', 'PARTICIPANT', 'KICKED', NOW())
                """);
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(17)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates/{id}/participants/invite-search", 951)
                        .param("query", "Invite")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[*].userId", containsInAnyOrder(10, 11)))
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/debates/{id}/participants/invite-search", 951)
                        .param("query", "Invite")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invite_sameTargetConcurrently_keepsUniqueParticipantAndSingleEvent() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (900, 'Concurrent Participant Invite', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(900, "Concurrent Participant Invite", "DRAFT", "PUBLIC");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> inviteWhenReady(900, ready, start));
            var second = executor.submit(() -> inviteWhenReady(900, ready, start));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int firstStatus = first.get(10, TimeUnit.SECONDS);
            int secondStatus = second.get(10, TimeUnit.SECONDS);
            assertThat(firstStatus).isIn(200, 409);
            assertThat(secondStatus).isIn(200, 409);
            assertThat(firstStatus == 200 || secondStatus == 200).isTrue();
        }

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_participants WHERE debate_id = 900 AND user_id = 3", Integer.class))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '900' AND payload_type LIKE '%ParticipantInvitedEvent%'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void invite_byCreatorAfterLeaving_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (135, 'Creator Invite After Leaving', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        seedMongoSessionWithCreator(135, "Creator Invite After Leaving", "DRAFT", "INVITE_ONLY", 1);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (230, 135, 1, 'OBSERVER', 'CREATOR', 'LEFT', NOW())
                """);

        mockMvc.perform(post("/debates/135/invite")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVITED"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"));
    }

    @Test
    void invite_blockedUser_returns403WithGenericInviteError() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (134, 'Blocked Invite Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(134, "Blocked Invite Test", "DRAFT", "PUBLIC");
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(3)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(post("/debates/134/invite")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 3}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(417))
                .andExpect(jsonPath("$.code").value("INVITATION_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message").value("User cannot be invited to this debate"));
    }

    @Test
    void invite_existingDeclinedParticipant_reusesRowAndReturns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (124, 'Reinvite Test', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (222, 124, 3, 'AGAINST', 'PARTICIPANT', 'DECLINED', NOW())
                """);

        mockMvc.perform(post("/debates/124/invite")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(222))
                .andExpect(jsonPath("$.status").value("INVITED"))
                .andExpect(jsonPath("$.side").value("OBSERVER"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"));

        var participantCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_participants WHERE debate_id = 124 AND user_id = 3",
                Integer.class);
        var participantStatus = jdbcTemplate.queryForObject(
                "SELECT status::text FROM debate_participants WHERE participant_id = 222",
                String.class);
        assertThat(participantCount).isEqualTo(1);
        assertThat(participantStatus).isEqualTo("INVITED");
    }

    @Test
    void accept_invitedParticipant_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (103, 'Accept Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(103, "Accept Test", "DRAFT", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (200, 103, 2, 'OBSERVER', 'PARTICIPANT', 'INVITED', NOW())
                """);

        mockMvc.perform(post("/debates/103/accept")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.side").value("OBSERVER"));
    }

    @Test
    void leave_acceptedParticipant_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (104, 'Leave Test', 1, 'SCHEDULED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(104, "Leave Test", "SCHEDULED", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (201, 104, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);

        mockMvc.perform(post("/debates/104/leave")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());
    }

    @Test
    void leave_creator_returns200AndPreservesCreatorRole() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (128, 'Creator Leave Test', 1, 'SCHEDULED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (228, 128, 1, 'OBSERVER', 'CREATOR', 'ACCEPTED', NOW())
                """);

        mockMvc.perform(post("/debates/128/leave")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "creator@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var participant = jdbcTemplate.queryForMap(
                "SELECT status::text AS status, role::text AS role FROM debate_participants WHERE participant_id = 228");
        assertThat(participant.get("status")).isEqualTo("LEFT");
        assertThat(participant.get("role")).isEqualTo("CREATOR");
    }

    @Test
    void kick_byModerator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (105, 'Kick Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(105, "Kick Test", "DRAFT", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (202, 105, 3, 'OBSERVER', 'MODERATOR', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (203, 105, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);

        mockMvc.perform(delete("/debates/105/kick/2")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "3")
                        .header("X-User-Email", "mod@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());
    }

    @Test
    void unkick_byModerator_kickedParticipant_returns200AndSetsLeft() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (125, 'Unkick Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(125, "Unkick Test", "DRAFT", "PUBLIC");
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (223, 125, 3, 'OBSERVER', 'MODERATOR', 'ACCEPTED', NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (224, 125, 2, 'OBSERVER', 'PARTICIPANT', 'KICKED', NOW())
                """);

        mockMvc.perform(post("/debates/125/unkick/2")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "3")
                        .header("X-User-Email", "mod@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());

        var status = jdbcTemplate.queryForObject(
                "SELECT status::text FROM debate_participants WHERE participant_id = 224", String.class);
        assertThat(status).isEqualTo("LEFT");
    }

    @Test
    void unkick_nonKickedParticipant_returns400() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (126, 'Invalid Unkick Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(126, "Invalid Unkick Test", "DRAFT", "PUBLIC");
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (225, 126, 2, 'OBSERVER', 'PARTICIPANT', 'LEFT', NOW())
                """);

        mockMvc.perform(post("/debates/126/unkick/2")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(413));
    }

    @Test
    void join_kickedParticipant_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (127, 'Kicked Join Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(127, "Kicked Join Test", "DRAFT", "PUBLIC");
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (226, 127, 2, 'OBSERVER', 'PARTICIPANT', 'KICKED', NOW())
                """);

        mockMvc.perform(post("/debates/127/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(412));
    }

    @Test
    void join_privateDebate_kickedParticipant_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (128, 'Private Kicked Join Test', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        seedMongoSession(128, "Private Kicked Join Test", "DRAFT", "INVITE_ONLY");
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (227, 128, 2, 'OBSERVER', 'PARTICIPANT', 'KICKED', NOW())
                """);

        mockMvc.perform(post("/debates/128/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(412));
    }

    @Test
    void invite_kickedParticipant_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (129, 'Kicked Invite Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(129, "Kicked Invite Test", "DRAFT", "PUBLIC");
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (228, 129, 2, 'OBSERVER', 'PARTICIPANT', 'KICKED', NOW())
                """);

        mockMvc.perform(post("/debates/129/invite")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 2}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(412));
    }

    @Test
    void accept_blockedInvitedParticipant_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (130, 'Blocked Accept Test', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (229, 130, 2, 'OBSERVER', 'PARTICIPANT', 'INVITED', NOW())
                """);
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(2)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(post("/debates/130/accept")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(402));
    }

    @Test
    void join_publicDebate_blockedUser_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (131, 'Blocked Public Join Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(131, "Blocked Public Join Test", "DRAFT", "PUBLIC");
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(2)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(post("/debates/131/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(402));
    }

    @Test
    void join_privateDebate_blockedUser_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (132, 'Blocked Private Join Test', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        seedMongoSession(132, "Blocked Private Join Test", "DRAFT", "INVITE_ONLY");
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(2)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(post("/debates/132/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(402));
    }

    @Test
    void join_thirdPartyDebate_blockBetweenOtherUsers_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (133, 'Third Party Join Test', 3, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSessionWithCreator(133, "Third Party Join Test", "DRAFT", "PUBLIC", 3);
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(2)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(post("/debates/133/join")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void assignModerator_byCreator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (106, 'Mod Assign', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(106, "Mod Assign", "DRAFT", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (204, 106, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);

        mockMvc.perform(post("/debates/106/moderator/2")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MODERATOR"))
                .andExpect(jsonPath("$.id").value(204));
    }

    @Test
    void removeModerator_byCreator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (107, 'Remove Mod', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(107, "Remove Mod", "DRAFT", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (205, 107, 2, 'OBSERVER', 'MODERATOR', 'ACCEPTED', NOW())
                """);

        mockMvc.perform(delete("/debates/107/moderator/2")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PARTICIPANT"))
                .andExpect(jsonPath("$.id").value(205));
    }

    @Test
    void approve_inviteOnlyDebate_creator_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (109, 'Approve Test', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        seedMongoSession(109, "Approve Test", "DRAFT", "INVITE_ONLY");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (206, 109, 3, 'OBSERVER', 'PARTICIPANT', 'JOIN_REQUESTED', NOW())
                """);

        mockMvc.perform(post("/debates/109/approve/3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.id").value(206));
    }

    @Test
    void decline_invitedParticipant_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (110, 'Decline Test', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(110, "Decline Test", "DRAFT", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (207, 110, 2, 'OBSERVER', 'PARTICIPANT', 'INVITED', NOW())
                """);

        mockMvc.perform(post("/debates/110/decline")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "user2@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk());
    }

    @Test
    void changeSide_observerToFor_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (111, 'Side Change', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(111, "Side Change", "LIVE", "PUBLIC");

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (208, 111, 2, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);

        mockMvc.perform(patch("/debates/111/side/2")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.side").value("FOR"))
                .andExpect(jsonPath("$.id").value(208));
    }

    @Test
    void changeSide_fullOneVsOneDebateSideToSide_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (112, 'Full Side Change', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (209, 112, 2, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW()),
                       (210, 112, 3, 'AGAINST', 'PARTICIPANT', 'ACCEPTED', NOW())
                """);

        mockMvc.perform(patch("/debates/112/side/2")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"AGAINST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.side").value("AGAINST"))
                .andExpect(jsonPath("$.id").value(209));

        var targetSide = jdbcTemplate.queryForObject(
                "SELECT side FROM debate_participants WHERE debate_id = 112 AND user_id = 2",
                String.class);
        assertThat(targetSide).isEqualTo("AGAINST");
    }

    @Test
    void getParticipants_returnsPage() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (108, 'Participants Page', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(108, "Participants Page", "DRAFT", "PUBLIC");

        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(108).build())
                .participants(List.of(
                        ParticipantItem.builder()
                                .participantId(1)
                                .user(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").build())
                                .side("OBSERVER").role("CREATOR").status("ACCEPTED").build(),
                        ParticipantItem.builder()
                                .participantId(2)
                                .user(UserEmbed.builder().userId(2).firstName("Jane").lastName("Smith").build())
                                .side("FOR").role("PARTICIPANT").status("ACCEPTED").build(),
                        ParticipantItem.builder()
                                .participantId(3)
                                .user(UserEmbed.builder().userId(3).firstName("Jack").lastName("Brown").build())
                                .side("AGAINST").role("MODERATOR").status("ACCEPTED").build()
                ))
                .build());

        mockMvc.perform(get("/debates/108/participants")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/debates/108/participants")
                        .param("role", "CREATOR", "MODERATOR")
                        .param("size", "1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/debates/108/participants")
                        .param("role", "CREATOR,MODERATOR")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].role", containsInAnyOrder("CREATOR", "MODERATOR")))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void getParticipants_privateDebate_creatorAfterLeaving_returnsPage() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (136, 'Private Creator Participants', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        seedMongoSessionWithCreator(136, "Private Creator Participants", "DRAFT", "INVITE_ONLY", 1);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (231, 136, 1, 'OBSERVER', 'CREATOR', 'LEFT', NOW())
                """);
        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(136).build())
                .participants(List.of(ParticipantItem.builder()
                        .participantId(231)
                        .user(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").build())
                        .side("OBSERVER").role("CREATOR").status("LEFT").build()))
                .build());

        mockMvc.perform(get("/debates/136/participants")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].role").value("CREATOR"))
                .andExpect(jsonPath("$.content[0].status").value("LEFT"));
    }

    private void seedMongoSession(Integer debateId, String title, String status, String visibility) {
        seedMongoSessionWithCreator(debateId, title, status, visibility, 1);
    }

    private void seedMongoSessionWithCreator(Integer debateId, String title, String status, String visibility,
                                              Integer creatorId) {
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title(title)
                .status(status)
                .format("ONE_VS_ONE")
                .visibility(visibility)
                .language("tr")
                .maxParticipants(2)
                .creator(UserEmbed.builder().userId(creatorId).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build());
    }

    private void saveInviteCandidateProfile(Integer userId, String userName) {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(userId)
                .firstName("Invite")
                .lastName("Candidate")
                .userName(userName)
                .enabled(true)
                .accountStatus("ACTIVE")
                .build());
    }

    private int inviteWhenReady(Integer debateId, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent participant invite start timed out");
        }
        return mockMvc.perform(post("/debates/{debateId}/invite", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": 3}"))
                .andReturn().getResponse().getStatus();
    }
}
