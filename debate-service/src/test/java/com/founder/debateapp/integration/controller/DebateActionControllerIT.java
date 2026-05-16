// DebateActionController integration tests — arguments + reactions (Redis-first for LIVE)
package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateArgumentDocument;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateReactionDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.ReactionType;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DebateActionControllerIT extends BaseIT {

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
                .andExpect(jsonPath("$.businessErrorCode").value(404));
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
                .andExpect(jsonPath("$.businessErrorCode").value(405));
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

        var request = new ReactionRequest(ReactionType.FIRE);

        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FIRE"))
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

        var addRequest = new ReactionRequest(ReactionType.FIRE);
        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", String.valueOf(userId))
                .header("X-User-Email", "test@test.com")
                .header("X-User-Roles", "USER")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(addRequest)))
                .andExpect(status().isOk());

        var updateRequest = new ReactionRequest(ReactionType.HEART);
        mockMvc.perform(put("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("HEART"))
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

        var addRequest = new ReactionRequest(ReactionType.FIRE);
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
                .type("LIKE")
                .createdAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates/{id}/argument/{argId}/reactions", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].type").value("LIKE"))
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

    private void seedLiveDebate(int debateId, int creatorId) {
        jdbcTemplate.execute("INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at) OVERRIDING SYSTEM VALUE VALUES (" + debateId + ", 'Test', " + creatorId + ", 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())");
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
