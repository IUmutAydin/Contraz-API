package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.ArrayList;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateChatControllerIT extends BaseIT {

    private void setupPublicSession(int debateId, int userId) {
        sessionMongoRepository.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Chat Debate")
                .slug("chat-debate")
                .topic("Topic")
                .status("LIVE")
                .format("FREE_FOR_ALL")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(10)
                .tags(new ArrayList<>())
                .creator(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                .build());
    }

    private void setupInviteOnlySession(int debateId, int creatorId) {
        sessionMongoRepository.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Private Chat")
                .slug("private-chat")
                .topic("Topic")
                .status("LIVE")
                .format("FREE_FOR_ALL")
                .visibility("INVITE_ONLY")
                .language("tr")
                .maxParticipants(10)
                .tags(new ArrayList<>())
                .creator(UserEmbed.builder().userId(creatorId).firstName("Test").lastName("User").userName("testuser").build())
                .build());
    }

    private void addParticipantToMongo(int debateId, int userId, String status) {
        participantMongoRepository.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(new ArrayList<>(java.util.List.of(
                        ParticipantItem.builder()
                                .participantId(1)
                                .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                                .side("FOR")
                                .role("PARTICIPANT")
                                .status(status)
                                .createdAt(Instant.now())
                                .build()
                )))
                .events(new ArrayList<>())
                .build());
    }

    @Test
    void sendMessage_inPublicDebate_returns200() throws Exception {
        var user = saveUser();
        setupPublicSession(1, user.getId());

        var request = new ChatMessageRequest("Hello everyone!", null);

        mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Hello everyone!"))
                .andExpect(jsonPath("$.userId").value(user.getId()));
    }

    @Test
    void sendMessage_inNonExistentDebate_returns404() throws Exception {
        var user = saveUser();
        var request = new ChatMessageRequest("Hello", null);

        mockMvc.perform(post("/debates/99999/chat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void editMessage_byOwner_returns200() throws Exception {
        var user = saveUser();
        setupPublicSession(1, user.getId());

        var sendRequest = new ChatMessageRequest("Original message", null);
        var result = mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(sendRequest)))
                .andExpect(status().isOk())
                .andReturn();

        var msgId = objectMapper.readTree(result.getResponse().getContentAsString()).get("messageId").asText();

        var editRequest = new ChatMessageEditRequest("Edited message");
        mockMvc.perform(put("/debates/1/chat/" + msgId)
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(editRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Edited message"));
    }

    @Test
    void editMessage_byNonOwner_returns403() throws Exception {
        var user = saveUser();
        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        setupPublicSession(1, user.getId());

        var sendRequest = new ChatMessageRequest("My message", null);
        var result = mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(sendRequest)))
                .andExpect(status().isOk())
                .andReturn();

        var msgId = objectMapper.readTree(result.getResponse().getContentAsString()).get("messageId").asText();

        var editRequest = new ChatMessageEditRequest("Hacked");
        mockMvc.perform(put("/debates/1/chat/" + msgId)
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(editRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteMessage_byOwner_returns204() throws Exception {
        var user = saveUser();
        setupPublicSession(1, user.getId());

        var sendRequest = new ChatMessageRequest("To be deleted", null);
        var result = mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(sendRequest)))
                .andExpect(status().isOk())
                .andReturn();

        var msgId = objectMapper.readTree(result.getResponse().getContentAsString()).get("messageId").asText();

        mockMvc.perform(delete("/debates/1/chat/" + msgId)
                        .header("Authorization", authToken(user)))
                .andExpect(status().isNoContent());
    }

    @Test
    void sendMessage_withReplyTo_returns200() throws Exception {
        var user = saveUser();
        setupPublicSession(1, user.getId());

        var sendRequest = new ChatMessageRequest("First message", null);
        var result = mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(sendRequest)))
                .andExpect(status().isOk())
                .andReturn();

        var firstMsgId = objectMapper.readTree(result.getResponse().getContentAsString()).get("messageId").asText();

        var replyRequest = new ChatMessageRequest("Reply to first", firstMsgId);
        mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(replyRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replyTo").value(firstMsgId));
    }

    @Test
    void sendMessage_inInviteOnlyByInvitedUser_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        setupInviteOnlySession(1, creator.getId());
        addParticipantToMongo(1, creator.getId(), "ACCEPTED");

        var invited = saveUser("invited@test.com", "Invited", "User", "invited");
        addParticipantToMongo(1, invited.getId(), "ACCEPTED");

        var request = new ChatMessageRequest("Hello from invited!", null);
        mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(invited))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Hello from invited!"));
    }

    @Test
    void sendMessage_inInviteOnlyByStranger_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        setupInviteOnlySession(1, creator.getId());

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        var request = new ChatMessageRequest("Hello!", null);

        mockMvc.perform(post("/debates/1/chat")
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }
}
