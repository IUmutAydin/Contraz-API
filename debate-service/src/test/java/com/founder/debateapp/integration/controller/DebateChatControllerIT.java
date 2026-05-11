package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.MessageItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateChatControllerIT extends BaseIT {

    @Test
    void send_publicDebate_returns200() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebate(debateId, 10);
        seedParticipant(debateId, userId);

        var request = new ChatMessageRequest("Hello!", null);

        mockMvc.perform(post("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Hello!"))
                .andExpect(jsonPath("$.userId").value(userId))
                .andExpect(jsonPath("$.deleted").value(false));
    }

    @Test
    void send_withoutAuth_returns401() throws Exception {
        var request = new ChatMessageRequest("Hello!", null);

        mockMvc.perform(post("/debates/{id}/chat", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void edit_ownMessage_returns200() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebate(debateId, 10);
        seedParticipant(debateId, userId);

        String msgId = UUID.randomUUID().toString();
        var userEmbed = UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build();
        var msg = MessageItem.builder()
                .messageId(msgId).user(userEmbed).content("Original")
                .createdAt(Instant.now()).deleted(false).build();
        mongoTemplate.save(DebateChatDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .messages(new ArrayList<>(List.of(msg)))
                .build());

        var editRequest = new ChatMessageEditRequest("Updated");

        mockMvc.perform(put("/debates/{id}/chat/{msgId}", debateId, msgId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(editRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated"));
    }

    @Test
    void delete_ownMessage_returns204() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebate(debateId, 10);
        seedParticipant(debateId, userId);

        String msgId = UUID.randomUUID().toString();
        var userEmbed = UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build();
        var msg = MessageItem.builder()
                .messageId(msgId).user(userEmbed).content("Original")
                .createdAt(Instant.now()).deleted(false).build();
        mongoTemplate.save(DebateChatDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .messages(new ArrayList<>(List.of(msg)))
                .build());

        mockMvc.perform(delete("/debates/{id}/chat/{msgId}", debateId, msgId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());
    }

    @Test
    void getMessages_returnsPage() throws Exception {
        int debateId = 1;
        int userId = 2;
        seedLiveDebate(debateId, 10);
        seedParticipant(debateId, userId);

        var userEmbed = UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build();
        var msg = MessageItem.builder()
                .messageId(UUID.randomUUID().toString()).user(userEmbed).content("Test message")
                .createdAt(Instant.now()).deleted(false).build();
        mongoTemplate.save(DebateChatDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .messages(new ArrayList<>(List.of(msg)))
                .build());

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isArray())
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

    private void seedParticipant(Integer debateId, Integer userId) {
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
