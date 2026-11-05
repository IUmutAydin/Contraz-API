// DebateActionController integration tests — arguments + reactions (Redis-first for LIVE)
package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateArgumentDocument;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateservice.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateservice.dto.request.debate.ReactionRequest;
import com.founder.debateservice.dto.response.debate.ArgumentPageResponse;
import com.founder.debateservice.dto.response.debate.ArgumentResponse;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DebateActionControllerIT extends BaseIT {

    private static final String FIRE = "\uD83D\uDD25";
    private static final String HEART = "\u2764";
    private static final String HEART_WITH_VS16 = "\u2764\uFE0F";
    private static final String THUMBS_UP = "\uD83D\uDC4D";
    private static final String THUMBS_DOWN = "\uD83D\uDC4E";
    private static final String CLAP = "\uD83D\uDC4F";
    private static final String SMILE = "\uD83D\uDE04";
    private static final String THINKING = "\uD83E\uDD14";
    private static final String UNICORN = "\uD83E\uDD84";
    private static final String FAMILY = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66";
    private static final String THUMBS_UP_DARK_SKIN = "\uD83D\uDC4D\uD83C\uDFFF";
    private static final List<String> ACCEPTED_EMOJIS =
            List.of(FIRE, HEART, THUMBS_UP, THUMBS_DOWN, CLAP, SMILE, THINKING);

    @Autowired
    private LiveDebateRedisRepository liveDebateRedisRepository;

    @Test
    void addArgument_liveDebate_acceptedParticipant_returns200() throws Exception {
        int debateId = 1;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        var request = new ArgumentCreateRequest("My argument content", null);

        mockMvc.perform(post("/debates/{id}/argument", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("My argument content"))
                .andExpect(jsonPath("$.user.userId").value(userId))
                .andExpect(jsonPath("$.side").value("FOR"))
                .andExpect(jsonPath("$.participantId").value(1));
    }

    @Test
    void addArgument_withReply_returnsParentPreview() throws Exception {
        int debateId = 752;
        int userId = 2;
        int creatorId = 99;
        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);
        String parentId = seedArgument(debateId, userId, "Parent argument");

        var request = new ArgumentCreateRequest("Reply argument", parentId);

        mockMvc.perform(post("/debates/{id}/argument", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replyTo.id").value(parentId))
                .andExpect(jsonPath("$.replyTo.user.userId").value(userId))
                .andExpect(jsonPath("$.replyTo.side").value("FOR"))
                .andExpect(jsonPath("$.replyTo.content").value("Parent argument"))
                .andExpect(jsonPath("$.replyTo.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.replyTo.deleted").value(false));
    }

    @Test
    void addArgument_observer_returns403() throws Exception {
        int debateId = 2;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "OBSERVER");
        seedUserProfile(userId);

        var request = new ArgumentCreateRequest("Should fail", null);

        mockMvc.perform(post("/debates/{id}/argument", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(415));
    }

    @Test
    void updateArgument_owner_returns200() throws Exception {
        int debateId = 3;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, userId, "Original argument");

        var request = new ArgumentUpdateRequest("Updated argument content");

        mockMvc.perform(put("/debates/{id}/argument/{argId}", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated argument content"))
                .andExpect(jsonPath("$.argumentId").value(argId))
                .andExpect(jsonPath("$.user.userId").value(userId));
    }

    @Test
    void updateArgument_notOwner_returns403() throws Exception {
        int debateId = 4;
        int userId = 2;
        int otherUserId = 99;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, otherUserId, "Original by other");

        var request = new ArgumentUpdateRequest("Trying to update");

        mockMvc.perform(put("/debates/{id}/argument/{argId}", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(430));
    }

    @Test
    void deleteArgument_owner_returns204() throws Exception {
        int debateId = 5;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, userId, "To be deleted");

        mockMvc.perform(delete("/debates/{id}/argument/{argId}", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());
    }

    @Test
    void addReaction_liveDebate_returns200() throws Exception {
        int debateId = 6;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "An argument to react to");

        var request = new ReactionRequest(FIRE);

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(FIRE))
                .andExpect(jsonPath("$.argumentId").value(argId))
                .andExpect(jsonPath("$.user.userId").value(userId));
    }

    @Test
    void updateReaction_liveDebate_returns200() throws Exception {
        int debateId = 7;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for reaction update");

        var addRequest = new ReactionRequest(FIRE);
        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", String.valueOf(userId))
                .header("X-User-Email", "test@test.com")
                .header("X-User-Roles", "USER")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(addRequest)))
                .andExpect(status().isOk());

        var updateRequest = new ReactionRequest(HEART);
        mockMvc.perform(put("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(HEART))
                .andExpect(jsonPath("$.argumentId").value(argId))
                .andExpect(jsonPath("$.user.userId").value(userId));
    }

    @Test
    void deleteReaction_liveDebate_returns204() throws Exception {
        int debateId = 8;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for reaction delete");

        var addRequest = new ReactionRequest(FIRE);
        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", String.valueOf(userId))
                .header("X-User-Email", "test@test.com")
                .header("X-User-Roles", "USER")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(addRequest)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());
    }

    @Test
    void getArguments_returnsPage() throws Exception {
        int debateId = 9;
        int userId = 2;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        seedArgument(debateId, userId, "First argument");
        seedArgument(debateId, userId, "Second argument");

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments").isArray())
                .andExpect(jsonPath("$.arguments.length()").value(2))
                .andExpect(jsonPath("$.hasOlder").isBoolean())
                .andExpect(jsonPath("$.hasNewer").isBoolean());
    }

    @Test
    void getArguments_withReply_returnsParentPreview() throws Exception {
        int debateId = 754;
        int userId = 2;
        int creatorId = 99;
        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);
        String parentId = seedArgument(debateId, userId, "Parent from list");
        mongoTemplate.save(DebateArgumentDocument.builder()
                .argumentId("argument-list-reply")
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participantId(1)
                .user(UserEmbed.builder()
                        .userId(userId)
                        .firstName("Test")
                        .lastName("User")
                        .userName("testuser")
                        .build())
                .side("FOR")
                .content("Child from list")
                .replyTo(parentId)
                .createdAt(Instant.now().plusSeconds(1))
                .build());

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments[1].replyTo.id").value(parentId))
                .andExpect(jsonPath("$.arguments[1].replyTo.content").value("Parent from list"))
                .andExpect(jsonPath("$.arguments[1].replyTo.side").value("FOR"))
                .andExpect(jsonPath("$.arguments[1].replyTo.user.userId").value(userId));
    }

    @Test
    void getArguments_withDeletedReply_hidesOnlyParentContent() throws Exception {
        int debateId = 755;
        int userId = 2;
        int creatorId = 99;
        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);
        var now = Instant.now();
        mongoTemplate.save(DebateArgumentDocument.builder()
                .argumentId("deleted-argument-parent")
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participantId(1)
                .user(UserEmbed.builder()
                        .userId(userId)
                        .firstName("Test")
                        .lastName("User")
                        .userName("testuser")
                        .build())
                .side("FOR")
                .content("Deleted parent content")
                .createdAt(now.minusSeconds(10))
                .deleted(true)
                .build());
        mongoTemplate.save(DebateArgumentDocument.builder()
                .argumentId("deleted-argument-reply")
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participantId(1)
                .user(UserEmbed.builder()
                        .userId(userId)
                        .firstName("Test")
                        .lastName("User")
                        .userName("testuser")
                        .build())
                .side("FOR")
                .content("Visible child")
                .replyTo("deleted-argument-parent")
                .createdAt(now)
                .build());

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(1))
                .andExpect(jsonPath("$.arguments[0].replyTo.id").value("deleted-argument-parent"))
                .andExpect(jsonPath("$.arguments[0].replyTo.deleted").value(true))
                .andExpect(jsonPath("$.arguments[0].replyTo.content").doesNotExist())
                .andExpect(jsonPath("$.arguments[0].replyTo.user.userId").value(userId))
                .andExpect(jsonPath("$.arguments[0].replyTo.user.userName").value("testuser"))
                .andExpect(jsonPath("$.arguments[0].replyTo.side").value("FOR"));
    }

    @Test
    void getReactions_byArgument_returns200() throws Exception {
        int debateId = 10;
        int userId = 99;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, userId, "Argument with reactions");

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").build())
                .type(FIRE)
                .createdAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates/{id}/argument/{argId}/reactions", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].type").value(FIRE))
                .andExpect(jsonPath("$[0].argumentId").value(argId))
                .andExpect(jsonPath("$[0].user.userId").value(userId));
    }

    @Test
    void getArguments_withCursor_returnsPaginatedResults() throws Exception {
        int debateId = 11;
        int userId = 99;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        for (int i = 0; i < 5; i++) {
            String argId = UUID.randomUUID().toString();
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(argId)
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds(60 - i * 10))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments").isArray())
                .andExpect(jsonPath("$.arguments.length()").value(3))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void addReaction_multipleUsers_differentTypes_returnsOk() throws Exception {
        int debateId = 201;
        int creatorId = 99;
        int userId1 = 10;
        int userId2 = 20;
        int userId3 = 30;

        seedLiveDebate(debateId, creatorId);

        jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (1, " + debateId + ", " + userId1 + ", 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())");
        jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (2, " + debateId + ", " + userId2 + ", 'AGAINST', 'PARTICIPANT', 'ACCEPTED', NOW())");
        jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (3, " + debateId + ", " + userId3 + ", 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())");

        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(
                        ParticipantItem.builder().participantId(1).user(UserEmbed.builder().userId(userId1).firstName("Test").lastName("User").userName("testuser").build()).side("FOR").role("PARTICIPANT").status("ACCEPTED").build(),
                        ParticipantItem.builder().participantId(2).user(UserEmbed.builder().userId(userId2).firstName("Test").lastName("User").userName("testuser").build()).side("AGAINST").role("PARTICIPANT").status("ACCEPTED").build(),
                        ParticipantItem.builder().participantId(3).user(UserEmbed.builder().userId(userId3).firstName("Test").lastName("User").userName("testuser").build()).side("OBSERVER").role("PARTICIPANT").status("ACCEPTED").build()
                ))
                .build());

        seedUserProfile(userId1);
        seedUserProfile(userId2);
        seedUserProfile(userId3);

        String argId = seedArgument(debateId, creatorId, "Argument for multi-user reactions");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId1))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(FIRE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(FIRE))
                .andExpect(jsonPath("$.user.userId").value(userId1));

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId2))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(HEART))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(HEART))
                .andExpect(jsonPath("$.user.userId").value(userId2));

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId3))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(CLAP))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(CLAP))
                .andExpect(jsonPath("$.user.userId").value(userId3));
    }

    @Test
    void addReaction_duplicate_sameArgument_returnsError() throws Exception {
        int debateId = 202;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for duplicate test");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(FIRE))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(HEART))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(433));
    }

    @Test
    void addReaction_allAcceptedEmojis_eachReturns200() throws Exception {
        int debateId = 203;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        var emojis = new ArrayList<>(ACCEPTED_EMOJIS);
        emojis.add(THUMBS_UP_DARK_SKIN);
        emojis.add(FAMILY);
        emojis.add(UNICORN);

        for (String emoji : emojis) {
            String argId = seedArgument(debateId, creatorId, "Argument for " + emoji);

            mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                            .header("X-Gateway-Secret", GATEWAY_SECRET)
                            .header("X-User-Id", String.valueOf(userId))
                            .header("X-User-Email", "test@test.com")
                            .header("X-User-Roles", "USER")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(toJson(new ReactionRequest(emoji))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.type").value(emoji));
        }
    }

    @Test
    void addReaction_variationSelector_returnsNormalizedEmoji() throws Exception {
        int debateId = 210;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for VS16 normalization");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(HEART_WITH_VS16))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(HEART));
    }

    @Test
    void addReaction_twoEmojis_returns400ReactionTypeInvalid() throws Exception {
        int debateId = 211;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for invalid emoji");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(FIRE + THUMBS_UP))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(436))
                .andExpect(jsonPath("$.code").value("REACTION_TYPE_INVALID"));
    }

    @Test
    void addReaction_stateValueSeparator_returns400ReactionTypeInvalid() throws Exception {
        int debateId = 212;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for separator rejection");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"|\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(436));
    }

    @Test
    void addReaction_blankType_returns400() throws Exception {
        int debateId = 213;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for blank type");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getArguments_liveDebate_reactionCountsContainAllEmojiTypes() throws Exception {
        int debateId = 214;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument with live counts");

        redisTemplate.opsForHash().put("debate:reactions:" + debateId, argId + ":" + FIRE, "3");
        redisTemplate.opsForHash().put("debate:reactions:" + debateId, argId + ":" + HEART, "1");
        redisTemplate.opsForHash().put("debate:reactions:" + debateId, argId + ":" + UNICORN, "2");
        redisTemplate.opsForHash().put("debate:reactions:" + debateId, argId + ":" + THUMBS_UP, "0");
        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(debateId)
                .title("Test")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .creatorId(creatorId)
                .tags(List.of())
                .createdAt(Instant.now())
                .build());

        var result = mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andReturn();

        var page = objectMapper.readValue(result.getResponse().getContentAsString(), ArgumentPageResponse.class);
        var counts = page.arguments().getFirst().reactionCounts();
        assertThat(counts)
                .containsEntry(FIRE, 3)
                .containsEntry(HEART, 1)
                .containsEntry(UNICORN, 2);
        assertThat(counts).doesNotContainKey(THUMBS_UP);
    }

    @Test
    void getArguments_myReactionIsScopedToRequestingUser() throws Exception {
        int debateId = 215;
        int creatorId = 99;
        int userA = 10;
        int userB = 20;

        seedLiveDebate(debateId, creatorId);
        seedParticipants(debateId, userA, userB);
        seedLiveCache(debateId, creatorId);

        String argOne = seedArgument(debateId, creatorId, "First argument");
        String argTwo = seedArgument(debateId, creatorId, "Second argument");

        react(debateId, argOne, userA, FIRE);
        react(debateId, argTwo, userA, HEART);

        var pageForA = fetchArguments(debateId, userA);
        assertThat(myReactionsOf(pageForA))
                .containsEntry(argOne, FIRE)
                .containsEntry(argTwo, HEART)
                .hasSize(2);

        var pageForB = fetchArguments(debateId, userB);
        assertThat(myReactionsOf(pageForB)).isEmpty();
        assertThat(pageForB.arguments()).allSatisfy(argument ->
                assertThat(argument.myReaction()).isNull());
        assertThat(reactionCountsOf(pageForB, argOne)).containsEntry(FIRE, 1);
    }

    @Test
    void getArguments_myReactionFollowsUpdateAndDelete() throws Exception {
        int debateId = 216;
        int creatorId = 99;
        int userId = 10;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);
        seedLiveCache(debateId, creatorId);

        String argId = seedArgument(debateId, creatorId, "Argument for reaction lifecycle");

        react(debateId, argId, userId, FIRE);
        assertThat(myReactionsOf(fetchArguments(debateId, userId))).containsEntry(argId, FIRE);

        mockMvc.perform(put("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(HEART))))
                .andExpect(status().isOk());
        assertThat(myReactionsOf(fetchArguments(debateId, userId))).containsEntry(argId, HEART);

        mockMvc.perform(delete("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());
        assertThat(myReactionsOf(fetchArguments(debateId, userId))).isEmpty();
    }

    @Test
    void getArguments_myReactionMongoFallbackIsScopedToRequestingUser() throws Exception {
        int debateId = 217;
        int creatorId = 99;
        int userA = 10;
        int userB = 20;

        seedLiveDebate(debateId, creatorId);
        seedParticipants(debateId, userA, userB);

        String argOne = seedArgument(debateId, creatorId, "First persisted argument");
        String argTwo = seedArgument(debateId, creatorId, "Second persisted argument");

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argOne)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userA).firstName("Test").build())
                .type(FIRE)
                .createdAt(Instant.now())
                .build());
        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argTwo)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userA).firstName("Test").build())
                .type(HEART)
                .createdAt(Instant.now())
                .build());
        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argOne)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userB).firstName("Test").build())
                .type(THUMBS_UP)
                .createdAt(Instant.now())
                .build());

        assertThat(myReactionsOf(fetchArguments(debateId, userA)))
                .containsEntry(argOne, FIRE)
                .containsEntry(argTwo, HEART)
                .hasSize(2);
        assertThat(myReactionsOf(fetchArguments(debateId, userB)))
                .containsExactly(Map.entry(argOne, THUMBS_UP));
    }

    @Test
    void updateReaction_nonExistent_returnsError() throws Exception {
        int debateId = 204;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for update non-existent");

        var request = new ReactionRequest(HEART);

        mockMvc.perform(put("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.businessErrorCode").value(434))
                .andExpect(jsonPath("$.code").value("REACTION_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Reaction not found"));
    }

    @Test
    void deleteReaction_nonExistent_returnsError() throws Exception {
        int debateId = 205;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for delete non-existent");

        mockMvc.perform(delete("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.businessErrorCode").value(434))
                .andExpect(jsonPath("$.code").value("REACTION_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Reaction not found"));
    }

    @Test
    void reactionLifecycle_addUpdateDelete_fullCycle() throws Exception {
        int debateId = 206;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId = seedArgument(debateId, creatorId, "Argument for lifecycle test");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(FIRE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(FIRE));

        mockMvc.perform(put("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(HEART))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(HEART));

        mockMvc.perform(delete("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(FIRE))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.businessErrorCode").value(434))
                .andExpect(jsonPath("$.code").value("REACTION_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Reaction not found"));
    }

    @Test
    void getReactions_multipleReactionsFromMongoDB_returnsAll() throws Exception {
        int debateId = 207;
        int creatorId = 99;
        int userId1 = 10;
        int userId2 = 20;

        seedLiveDebate(debateId, creatorId);

        jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (1, " + debateId + ", " + userId1 + ", 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())");
        jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (2, " + debateId + ", " + userId2 + ", 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())");

        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(
                        ParticipantItem.builder().participantId(1).user(UserEmbed.builder().userId(userId1).firstName("Test").lastName("User").userName("testuser").build()).side("FOR").role("PARTICIPANT").status("ACCEPTED").build(),
                        ParticipantItem.builder().participantId(2).user(UserEmbed.builder().userId(userId2).firstName("Test").lastName("User").userName("testuser").build()).side("FOR").role("PARTICIPANT").status("ACCEPTED").build()
                ))
                .build());

        seedUserProfile(userId1);
        seedUserProfile(userId2);

        String argId = seedArgument(debateId, creatorId, "Argument with multiple reactions");

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userId1).firstName("Test").lastName("User").userName("testuser").build())
                .type(FIRE)
                .createdAt(Instant.now())
                .build());

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userId2).firstName("Test").lastName("User").userName("testuser").build())
                .type(HEART)
                .createdAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates/{id}/argument/{argId}/reactions", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId1))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].type").value(org.hamcrest.Matchers.containsInAnyOrder(FIRE, HEART)));
    }

    @Test
    void getArguments_withReactions_includesReactionCounts() throws Exception {
        int debateId = 208;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId1 = seedArgument(debateId, creatorId, "Argument one with reactions");
        String argId2 = seedArgument(debateId, creatorId, "Argument two with reactions");

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argId1)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                .type(FIRE)
                .createdAt(Instant.now())
                .build());

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argId1)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(999).firstName("Other").lastName("User").userName("other").build())
                .type(FIRE)
                .createdAt(Instant.now())
                .build());

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argId1)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(888).firstName("Another").lastName("User").userName("another").build())
                .type(HEART)
                .createdAt(Instant.now())
                .build());

        mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argId2)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                .type(CLAP)
                .createdAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments").isArray())
                .andExpect(jsonPath("$.arguments.length()").value(2))
                .andExpect(jsonPath("$.arguments[?(@.argumentId=='" + argId1 + "')].reactionCounts").exists())
                .andExpect(jsonPath("$.arguments[?(@.argumentId=='" + argId2 + "')].reactionCounts").exists());
    }

    @Test
    void addReaction_twoArguments_separateReactions() throws Exception {
        int debateId = 209;
        int userId = 10;
        int creatorId = 99;

        seedLiveDebate(debateId, creatorId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        String argId1 = seedArgument(debateId, creatorId, "First argument");
        String argId2 = seedArgument(debateId, creatorId, "Second argument");

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId1)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(FIRE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(FIRE))
                .andExpect(jsonPath("$.argumentId").value(argId1));

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId2)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(HEART))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(HEART))
                .andExpect(jsonPath("$.argumentId").value(argId2));
    }

    @Test
    void getArguments_15arguments_defaultLimit_returnsAll() throws Exception {
        int debateId = 100;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(UUID.randomUUID().toString())
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((14L - i) * 10))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(15))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.arguments[0].content").value("Argument 0"))
                .andExpect(jsonPath("$.arguments[14].content").value("Argument 14"));
    }

    @Test
    void getArguments_15arguments_limit5_initialLoad_returns5WithHasOlderTrue() throws Exception {
        int debateId = 101;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(UUID.randomUUID().toString())
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((14L - i) * 10))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(5))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getArguments_cursorBefore_returnsOlderArguments() throws Exception {
        int debateId = 102;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        List<String> argIds = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            String argId = UUID.randomUUID().toString();
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(argId)
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((14L - i) * 10))
                    .deleted(false)
                    .build());
            argIds.add(argId);
        }

        MvcResult initialResult = mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andReturn();

        ArgumentPageResponse initialPage = objectMapper.readValue(
                initialResult.getResponse().getContentAsString(), ArgumentPageResponse.class);
        String oldestArgId = initialPage.arguments().get(0).argumentId();

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("cursor", oldestArgId)
                        .param("direction", "BEFORE")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(5))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getArguments_cursorAfter_returnsNewerArguments() throws Exception {
        int debateId = 103;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        List<String> argIds = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            String argId = UUID.randomUUID().toString();
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(argId)
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((14L - i) * 10))
                    .deleted(false)
                    .build());
            argIds.add(argId);
        }

        String cursorArgId = argIds.get(2);

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("cursor", cursorArgId)
                        .param("direction", "AFTER")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(5))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(true));
    }

    @Test
    void getArguments_cursorBefore_noOlder_returnsHasOlderFalse() throws Exception {
        int debateId = 104;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        List<String> argIds = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            String argId = UUID.randomUUID().toString();
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(argId)
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((14L - i) * 10))
                    .deleted(false)
                    .build());
            argIds.add(argId);
        }

        String cursorArgId = argIds.get(1);

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("cursor", cursorArgId)
                        .param("direction", "BEFORE")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(1))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getArguments_cursorAfter_lastPage_returnsHasNewerFalse() throws Exception {
        int debateId = 105;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        List<String> argIds = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            String argId = UUID.randomUUID().toString();
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(argId)
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((14L - i) * 10))
                    .deleted(false)
                    .build());
            argIds.add(argId);
        }

        String cursorArgId = argIds.get(13);

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("cursor", cursorArgId)
                        .param("direction", "AFTER")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(1))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getArguments_exactlyMatchingLimit_hasOlderTrue() throws Exception {
        int debateId = 106;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        for (int i = 0; i < 5; i++) {
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(UUID.randomUUID().toString())
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((4L - i) * 10))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("limit", "4")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(4))
                .andExpect(jsonPath("$.hasOlder").value(true));
    }

    @Test
    void getArguments_deletedArguments_areExcluded() throws Exception {
        int debateId = 107;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        List<String> argIds = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String argId = UUID.randomUUID().toString();
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(argId)
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((9L - i) * 10))
                    .deleted(false)
                    .build());
            argIds.add(argId);
        }

        for (int idx : new int[]{2, 5, 8}) {
            var query = Query.query(Criteria.where("argumentId").is(argIds.get(idx)));
            mongoTemplate.updateFirst(query, new Update().set("deleted", true), DebateArgumentDocument.class);
        }

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(7))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getArguments_multipleSides_mixedInChronologicalOrder() throws Exception {
        int debateId = 108;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        for (int i = 0; i < 8; i++) {
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(UUID.randomUUID().toString())
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side(i % 2 == 0 ? "FOR" : "AGAINST")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((7L - i) * 10))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(8))
                .andExpect(jsonPath("$.arguments[0].side").value("FOR"))
                .andExpect(jsonPath("$.arguments[1].side").value("AGAINST"))
                .andExpect(jsonPath("$.arguments[2].side").value("FOR"))
                .andExpect(jsonPath("$.arguments[3].side").value("AGAINST"))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getArguments_fullPaginationWalk_12arguments() throws Exception {
        int debateId = 109;
        int userId = 99;

        seedLiveDebate(debateId, userId);
        seedParticipant(debateId, userId, "FOR");
        seedUserProfile(userId);

        List<String> argIds = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            String argId = UUID.randomUUID().toString();
            mongoTemplate.save(DebateArgumentDocument.builder()
                    .argumentId(argId)
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .participantId(1)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR")
                    .content("Argument " + i)
                    .createdAt(Instant.now().minusSeconds((11L - i) * 10))
                    .deleted(false)
                    .build());
            argIds.add(argId);
        }

        MvcResult page1Result = mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(3))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andReturn();

        ArgumentPageResponse page1 = objectMapper.readValue(
                page1Result.getResponse().getContentAsString(), ArgumentPageResponse.class);
        assertThat(page1.arguments()).hasSize(3);
        assertThat(page1.arguments().get(0).content()).isEqualTo("Argument 8");
        assertThat(page1.arguments().get(2).content()).isEqualTo("Argument 10");
        String cursorBefore1 = page1.arguments().get(0).argumentId();

        MvcResult page2Result = mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("cursor", cursorBefore1)
                        .param("direction", "BEFORE")
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(3))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andReturn();

        ArgumentPageResponse page2 = objectMapper.readValue(
                page2Result.getResponse().getContentAsString(), ArgumentPageResponse.class);
        assertThat(page2.arguments()).hasSize(3);
        assertThat(page2.arguments().get(0).content()).isEqualTo("Argument 4");
        assertThat(page2.arguments().get(2).content()).isEqualTo("Argument 6");
        String cursorBefore2 = page2.arguments().get(0).argumentId();

        MvcResult page3Result = mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("cursor", cursorBefore2)
                        .param("direction", "BEFORE")
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(3))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andReturn();

        ArgumentPageResponse page3 = objectMapper.readValue(
                page3Result.getResponse().getContentAsString(), ArgumentPageResponse.class);
        assertThat(page3.arguments()).hasSize(3);
        assertThat(page3.arguments().get(0).content()).isEqualTo("Argument 0");
        assertThat(page3.arguments().get(2).content()).isEqualTo("Argument 2");
        String cursorBefore3 = page3.arguments().get(0).argumentId();

        MvcResult page4Result = mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .param("cursor", cursorBefore3)
                        .param("direction", "BEFORE")
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments.length()").value(0))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andReturn();

        ArgumentPageResponse page4 = objectMapper.readValue(
                page4Result.getResponse().getContentAsString(), ArgumentPageResponse.class);
        assertThat(page4.arguments()).isEmpty();
    }

    private void seedParticipants(int debateId, int... userIds) {
        var items = new ArrayList<ParticipantItem>();
        int participantId = 1;
        for (int userId : userIds) {
            jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (" + participantId + ", " + debateId + ", " + userId + ", 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())");
            seedUserProfile(userId);
            items.add(ParticipantItem.builder()
                    .participantId(participantId)
                    .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                    .side("FOR").role("PARTICIPANT").status("ACCEPTED").build());
            participantId++;
        }
        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(items)
                .build());
    }

    private void seedLiveCache(int debateId, int creatorId) {
        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(debateId)
                .title("Test")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .creatorId(creatorId)
                .tags(List.of())
                .createdAt(Instant.now())
                .build());
    }

    private void react(int debateId, String argId, int userId, String emoji) throws Exception {
        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(emoji))))
                .andExpect(status().isOk());
    }

    private ArgumentPageResponse fetchArguments(int debateId, int userId) throws Exception {
        var result = mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), ArgumentPageResponse.class);
    }

    private Map<String, String> myReactionsOf(ArgumentPageResponse page) {
        Map<String, String> result = new LinkedHashMap<>();
        for (ArgumentResponse argument : page.arguments()) {
            if (argument.myReaction() != null) {
                result.put(argument.argumentId(), argument.myReaction());
            }
        }
        return result;
    }

    private Map<String, Integer> reactionCountsOf(ArgumentPageResponse page, String argumentId) {
        return page.arguments().stream()
                .filter(argument -> argumentId.equals(argument.argumentId()))
                .findFirst()
                .map(ArgumentResponse::reactionCounts)
                .orElse(Map.of());
    }

    private void seedLiveDebate(int debateId, int creatorId) {        jdbcTemplate.execute("INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at) OVERRIDING SYSTEM VALUE VALUES (" + debateId + ", 'Test', " + creatorId + ", 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())");
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId).title("Test").status("LIVE").format("ONE_VS_ONE").visibility("PUBLIC")
                .creator(UserEmbed.builder().userId(creatorId).firstName("John").lastName("Doe").build())
                .tags(List.of()).build());
    }

    private void seedParticipant(int debateId, int userId, String side) {
        jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (1, " + debateId + ", " + userId + ", '" + side + "', 'PARTICIPANT', 'ACCEPTED', NOW())");
        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(ParticipantItem.builder()
                        .participantId(1).user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").build())
                        .side(side).role("PARTICIPANT").status("ACCEPTED").build()))
                .build());
    }

    private void seedUserProfile(int userId) {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(userId).firstName("Test").lastName("User").userName("testuser")
                .email("test@test.com").enabled(true).build());
    }

    private String seedArgument(int debateId, int userId, String content) {
        String argId = UUID.randomUUID().toString();
        mongoTemplate.save(DebateArgumentDocument.builder()
                .argumentId(argId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participantId(1)
                .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                .side("FOR")
                .content(content)
                .createdAt(Instant.now())
                .deleted(false)
                .build());
        return argId;
    }
}
