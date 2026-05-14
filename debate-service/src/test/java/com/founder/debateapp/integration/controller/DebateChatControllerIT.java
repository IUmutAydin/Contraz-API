package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateMessageDocument;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateChatControllerIT extends BaseIT {

    @Test
    void send_publicDebate_returns200() throws Exception {
        int debateId = 600;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        var request = new ChatMessageRequest("Hello world", null);

        mockMvc.perform(post("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Hello world"))
                .andExpect(jsonPath("$.user.userId").value(userId))
                .andExpect(jsonPath("$.user.firstName").value("Test"))
                .andExpect(jsonPath("$.user.userName").value("testuser"))
                .andExpect(jsonPath("$.deleted").value(false))
                .andExpect(jsonPath("$.messageId").isNotEmpty());
    }

    @Test
    void send_withoutAuth_returns401() throws Exception {
        var request = new ChatMessageRequest("Hello", null);

        mockMvc.perform(post("/debates/{id}/chat", 600)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void edit_ownMessage_returns200() throws Exception {
        int debateId = 601;
        int userId = 10;
        String msgId = "msg-edit-own";
        seedDebateWithParticipant(debateId, userId);
        seedMessage(debateId, msgId, userId, "Original text");

        var editRequest = new ChatMessageEditRequest("Updated text");

        mockMvc.perform(put("/debates/{id}/chat/{msgId}", debateId, msgId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(editRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated text"))
                .andExpect(jsonPath("$.editedAt").isNotEmpty())
                .andExpect(jsonPath("$.messageId").value(msgId));
    }

    @Test
    void edit_notOwner_returns403() throws Exception {
        int debateId = 602;
        int requesterId = 10;
        int ownerId = 20;
        String msgId = "msg-not-owner-edit";
        seedDebateWithTwoParticipants(debateId, requesterId, ownerId);
        seedMessage(debateId, msgId, ownerId, "Owner's message");

        var editRequest = new ChatMessageEditRequest("Hacked content");

        mockMvc.perform(put("/debates/{id}/chat/{msgId}", debateId, msgId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(requesterId))
                        .header("X-User-Email", "alice@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(editRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(405));
    }

    @Test
    void delete_ownMessage_returns204() throws Exception {
        int debateId = 603;
        int userId = 10;
        String msgId = "msg-delete-own";
        seedDebateWithParticipant(debateId, userId);
        seedMessage(debateId, msgId, userId, "Delete me");

        mockMvc.perform(delete("/debates/{id}/chat/{msgId}", debateId, msgId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_notOwner_returns403() throws Exception {
        int debateId = 604;
        int requesterId = 10;
        int ownerId = 20;
        String msgId = "msg-not-owner-delete";
        seedDebateWithTwoParticipants(debateId, requesterId, ownerId);
        seedMessage(debateId, msgId, ownerId, "Owner's message");

        mockMvc.perform(delete("/debates/{id}/chat/{msgId}", debateId, msgId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(requesterId))
                        .header("X-User-Email", "alice@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(405));
    }

    @Test
    void getMessages_returnsPage() throws Exception {
        int debateId = 605;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        var now = Instant.now();
        mongoTemplate.save(DebateMessageDocument.builder()
                .messageId("msg-page-1").session(debateSessionEmbed(debateId))
                .user(userEmbed(userId)).content("Alpha").createdAt(now.minusSeconds(10)).deleted(false)
                .build());
        mongoTemplate.save(DebateMessageDocument.builder()
                .messageId("msg-page-2").session(debateSessionEmbed(debateId))
                .user(userEmbed(userId)).content("Beta").createdAt(now).deleted(false)
                .build());

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isArray())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].content").value("Alpha"))
                .andExpect(jsonPath("$.messages[1].content").value("Beta"))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getMessages_noMessages_returnsEmptyPage() throws Exception {
        int debateId = 606;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isEmpty())
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    private void seedDebateWithParticipant(Integer debateId, Integer userId) {
        jdbcTemplate.execute(String.format("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, 'Test Debate', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """, debateId));
        jdbcTemplate.execute(String.format("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, %d, %d, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """, debateId, debateId, userId));

        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId).title("Test Debate").status("LIVE").format("ONE_VS_ONE").visibility("PUBLIC")
                .creator(UserEmbed.builder().userId(1).firstName("Creator").lastName("One").userName("creator1").build())
                .tags(List.of()).deleted(false).build());

        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(debateSessionEmbed(debateId))
                .participants(List.of(ParticipantItem.builder()
                        .participantId(debateId)
                        .user(userEmbed(userId))
                        .side("OBSERVER").role("PARTICIPANT").status("ACCEPTED").build()))
                .build());

        mongoTemplate.save(UserProfileDocument.builder()
                .userId(userId).firstName("Test").lastName("User").userName("testuser")
                .email("test@test.com").enabled(true).build());
    }

    private void seedDebateWithTwoParticipants(Integer debateId, Integer userIdA, Integer userIdB) {
        jdbcTemplate.execute(String.format("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, 'Test Debate', 1, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """, debateId));
        jdbcTemplate.execute(String.format("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, %d, %d, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """, debateId * 10, debateId, userIdA));
        jdbcTemplate.execute(String.format("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, %d, %d, 'OBSERVER', 'PARTICIPANT', 'ACCEPTED', NOW())
                """, debateId * 10 + 1, debateId, userIdB));

        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId).title("Test Debate").status("LIVE").format("ONE_VS_ONE").visibility("PUBLIC")
                .creator(UserEmbed.builder().userId(1).firstName("Creator").lastName("One").userName("creator1").build())
                .tags(List.of()).deleted(false).build());

        var participants = new ArrayList<ParticipantItem>();
        participants.add(ParticipantItem.builder()
                .participantId(debateId * 10)
                .user(userEmbed(userIdA))
                .side("OBSERVER").role("PARTICIPANT").status("ACCEPTED").build());
        participants.add(ParticipantItem.builder()
                .participantId(debateId * 10 + 1)
                .user(userEmbed(userIdB))
                .side("OBSERVER").role("PARTICIPANT").status("ACCEPTED").build());
        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(debateSessionEmbed(debateId))
                .participants(participants).build());

        mongoTemplate.save(UserProfileDocument.builder()
                .userId(userIdA).firstName("Alice").lastName("Alpha").userName("alice")
                .email("alice@test.com").enabled(true).build());
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(userIdB).firstName("Bob").lastName("Beta").userName("bob")
                .email("bob@test.com").enabled(true).build());
    }

    private void seedMessage(Integer debateId, String msgId, Integer userId, String content) {
        mongoTemplate.save(DebateMessageDocument.builder()
                .messageId(msgId)
                .session(debateSessionEmbed(debateId))
                .user(userEmbed(userId))
                .content(content)
                .createdAt(Instant.now())
                .deleted(false)
                .build());
    }

    private SessionEmbed debateSessionEmbed(Integer debateId) {
        return SessionEmbed.builder().debateId(debateId).build();
    }

    private UserEmbed userEmbed(Integer userId) {
        return UserEmbed.builder()
                .userId(userId).firstName("Test").lastName("User").userName("testuser").build();
    }
}
