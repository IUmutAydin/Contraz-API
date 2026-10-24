package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateMessageDocument;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateservice.dto.request.debate.ChatMessageRequest;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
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
    void send_withReply_returnsParentPreview() throws Exception {
        int debateId = 751;
        int userId = 10;
        String parentId = "550e8400-e29b-41d4-a716-446655440003";
        seedDebateWithParticipant(debateId, userId);
        seedMessage(debateId, parentId, userId, "Parent message");

        var request = new ChatMessageRequest("Reply message", parentId);

        mockMvc.perform(post("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replyTo.id").value(parentId))
                .andExpect(jsonPath("$.replyTo.user.userId").value(userId))
                .andExpect(jsonPath("$.replyTo.content").value("Parent message"))
                .andExpect(jsonPath("$.replyTo.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.replyTo.deleted").value(false));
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
                .andExpect(jsonPath("$.businessErrorCode").value(430));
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
                .andExpect(jsonPath("$.businessErrorCode").value(430));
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
    void getMessages_withReply_returnsParentPreview() throws Exception {
        int debateId = 753;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);
        var now = Instant.now();
        mongoTemplate.save(DebateMessageDocument.builder()
                .messageId("chat-list-parent")
                .session(debateSessionEmbed(debateId))
                .user(userEmbed(userId))
                .content("Parent from list")
                .createdAt(now.minusSeconds(10))
                .build());
        mongoTemplate.save(DebateMessageDocument.builder()
                .messageId("chat-list-reply")
                .session(debateSessionEmbed(debateId))
                .user(userEmbed(userId))
                .content("Child from list")
                .replyTo("chat-list-parent")
                .createdAt(now)
                .build());

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[1].replyTo.id").value("chat-list-parent"))
                .andExpect(jsonPath("$.messages[1].replyTo.content").value("Parent from list"))
                .andExpect(jsonPath("$.messages[1].replyTo.user.userId").value(userId));
    }

    @Test
    void getMessages_withDeletedReply_hidesOnlyParentContent() throws Exception {
        int debateId = 755;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);
        var now = Instant.now();
        mongoTemplate.save(DebateMessageDocument.builder()
                .messageId("deleted-chat-parent")
                .session(debateSessionEmbed(debateId))
                .user(userEmbed(userId))
                .content("Deleted parent content")
                .createdAt(now.minusSeconds(10))
                .deleted(true)
                .build());
        mongoTemplate.save(DebateMessageDocument.builder()
                .messageId("deleted-chat-reply")
                .session(debateSessionEmbed(debateId))
                .user(userEmbed(userId))
                .content("Visible child")
                .replyTo("deleted-chat-parent")
                .createdAt(now)
                .build());

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].replyTo.id").value("deleted-chat-parent"))
                .andExpect(jsonPath("$.messages[0].replyTo.deleted").value(true))
                .andExpect(jsonPath("$.messages[0].replyTo.content").doesNotExist())
                .andExpect(jsonPath("$.messages[0].replyTo.user.userId").value(userId))
                .andExpect(jsonPath("$.messages[0].replyTo.user.userName").value("testuser"));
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

    @Test
    void getMessages_15messages_defaultLimit_returns20orLess() throws Exception {
        int debateId = 700;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((14 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(15))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 0"))
                .andExpect(jsonPath("$.messages[14].content").value("Msg 14"));
    }

    @Test
    void getMessages_15messages_limit5_initialLoad_hasOlderTrue() throws Exception {
        int debateId = 701;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((14 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(5))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getMessages_cursorBefore_returnsOlderMessages() throws Exception {
        int debateId = 702;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((14 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("cursor", "msg-cursor-" + debateId + "-9")
                        .param("direction", "BEFORE")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(5))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 3"));
    }

    @Test
    void getMessages_cursorAfter_returnsNewerMessages() throws Exception {
        int debateId = 703;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((14 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("cursor", "msg-cursor-" + debateId + "-2")
                        .param("direction", "AFTER")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(5))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(true))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 3"));
    }

    @Test
    void getMessages_cursorBefore_noOlderMessages_returnsHasOlderFalse() throws Exception {
        int debateId = 704;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((14 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("cursor", "msg-cursor-" + debateId + "-1")
                        .param("direction", "BEFORE")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 0"));
    }

    @Test
    void getMessages_cursorAfter_lastPage_returnsHasNewerFalse() throws Exception {
        int debateId = 705;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 15; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((14 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("cursor", "msg-cursor-" + debateId + "-13")
                        .param("direction", "AFTER")
                        .param("limit", "5")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 14"));
    }

    @Test
    void getMessages_exactlyMatchingLimit_hasOlderTrue() throws Exception {
        int debateId = 706;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 5; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((4 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("limit", "4")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(4))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getMessages_deletedMessages_areExcluded() throws Exception {
        int debateId = 707;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 10; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((9 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mongoTemplate.updateFirst(
                Query.query(Criteria.where("messageId").is("msg-cursor-" + debateId + "-2")),
                new Update().set("deleted", true),
                DebateMessageDocument.class);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("messageId").is("msg-cursor-" + debateId + "-5")),
                new Update().set("deleted", true),
                DebateMessageDocument.class);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("messageId").is("msg-cursor-" + debateId + "-8")),
                new Update().set("deleted", true),
                DebateMessageDocument.class);

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(7))
                .andExpect(jsonPath("$.hasOlder").value(false))
                .andExpect(jsonPath("$.hasNewer").value(false));
    }

    @Test
    void getMessages_publicDebate_nonParticipant_returns200() throws Exception {
        int debateId = 708;
        int participantId = 10;
        int nonParticipantId = 999;
        seedDebateWithParticipant(debateId, participantId);

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(nonParticipantId))
                        .header("X-User-Email", "other@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isArray());
    }

    @Test
    void getMessages_cursorDirectionBefore_withLimit3_paginatesThroughAll() throws Exception {
        int debateId = 709;
        int userId = 10;
        seedDebateWithParticipant(debateId, userId);

        Instant baseTime = Instant.now();
        for (int i = 0; i < 12; i++) {
            mongoTemplate.save(DebateMessageDocument.builder()
                    .messageId("msg-cursor-" + debateId + "-" + i)
                    .session(debateSessionEmbed(debateId))
                    .user(userEmbed(userId))
                    .content("Msg " + i)
                    .createdAt(baseTime.minusSeconds((11 - i) * 10L))
                    .deleted(false)
                    .build());
        }

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 8"))
                .andExpect(jsonPath("$.messages[2].content").value("Msg 10"));

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("cursor", "msg-cursor-" + debateId + "-8")
                        .param("direction", "BEFORE")
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 4"))
                .andExpect(jsonPath("$.messages[2].content").value("Msg 6"));

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("cursor", "msg-cursor-" + debateId + "-4")
                        .param("direction", "BEFORE")
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.hasOlder").value(true))
                .andExpect(jsonPath("$.hasNewer").value(false))
                .andExpect(jsonPath("$.messages[0].content").value("Msg 0"))
                .andExpect(jsonPath("$.messages[2].content").value("Msg 2"));

        mockMvc.perform(get("/debates/{id}/chat", debateId)
                        .param("cursor", "msg-cursor-" + debateId + "-0")
                        .param("direction", "BEFORE")
                        .param("limit", "3")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(0))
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
