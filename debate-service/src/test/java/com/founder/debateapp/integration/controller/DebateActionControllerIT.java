package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ArgumentItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.document.debate.ReactionType;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateActionControllerIT extends BaseIT {

    @Test
    void addArgument_liveDebate_acceptedParticipant_returns200() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebateWithParticipant(debateId, userId);

        var request = new ArgumentCreateRequest("My argument", null);

        mockMvc.perform(post("/debates/{id}/argument", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("My argument"))
                .andExpect(jsonPath("$.userId").value(userId));
    }

    @Test
    void updateArgument_owner_returns200() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebate(debateId, 10);

        String argId = UUID.randomUUID().toString();
        var userEmbed = UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build();
        var arg = ArgumentItem.builder()
                .argumentId(argId).participantId(1).user(userEmbed).side("OBSERVER")
                .content("Original argument").createdAt(Instant.now()).build();
        mongoTemplate.save(DebateActionDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .arguments(new ArrayList<>(List.of(arg)))
                .build());

        var request = new ArgumentUpdateRequest("Updated arg", null);

        mockMvc.perform(put("/debates/{id}/argument/{argId}", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated arg"));
    }

    @Test
    void addReaction_liveDebate_returns200() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebateWithParticipant(debateId, userId);

        String argId = UUID.randomUUID().toString();
        var otherUserEmbed = UserEmbed.builder().userId(99).firstName("Other").lastName("User").userName("otheruser").build();
        var arg = ArgumentItem.builder()
                .argumentId(argId).participantId(1).user(otherUserEmbed).side("FOR")
                .content("An argument").createdAt(Instant.now()).build();
        mongoTemplate.save(DebateActionDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .arguments(new ArrayList<>(List.of(arg)))
                .build());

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
                .andExpect(jsonPath("$.userId").value(userId));
    }

    @Test
    void getArguments_returnsPage() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebate(debateId, 10);

        var userEmbed = UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build();
        var arg = ArgumentItem.builder()
                .argumentId(UUID.randomUUID().toString()).participantId(1).user(userEmbed).side("OBSERVER")
                .content("Test argument").createdAt(Instant.now()).build();
        mongoTemplate.save(DebateActionDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .arguments(new ArrayList<>(List.of(arg)))
                .build());

        mockMvc.perform(get("/debates/{id}/arguments", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.arguments").isArray())
                .andExpect(jsonPath("$.hasOlder").isBoolean())
                .andExpect(jsonPath("$.hasNewer").isBoolean());
    }

    private void seedLiveDebate(Integer debateId, Integer creatorId) {
        jdbcTemplate.execute("INSERT INTO debates (debate_id, title, slug, creator_id, status, format, visibility, language, max_participants, created_at) OVERRIDING SYSTEM VALUE VALUES (" + debateId + ", 'Test', 'test-" + debateId + "', " + creatorId + ", 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())");
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId).title("Test").slug("test-" + debateId).topic("topic")
                .status("LIVE").format("ONE_VS_ONE").visibility("PUBLIC")
                .creator(UserEmbed.builder().userId(creatorId).firstName("John").lastName("Doe").build())
                .tags(List.of()).build());
    }

    private void seedLiveDebateWithParticipant(Integer debateId, Integer userId) {
        seedLiveDebate(debateId, 99);
        jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (1, " + debateId + ", " + userId + ", 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())");
        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(ParticipantItem.builder()
                        .participantId(1).user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").build())
                        .side("OBSERVER").role("PARTICIPANT").status("ACCEPTED").build()))
                .build());
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(userId).firstName("Test").lastName("User").userName("testuser")
                .email("test@test.com").enabled(true).build());
    }
}
