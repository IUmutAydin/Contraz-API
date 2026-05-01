package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.entity.debate.ReactionType;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateActionControllerIT extends BaseIT {

    private void setupLiveSessionAndParticipant(int debateId, int userId) {
        sessionMongoRepository.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Live Debate")
                .slug("live-debate")
                .topic("Topic")
                .status("LIVE")
                .format("FREE_FOR_ALL")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(10)
                .tags(new ArrayList<>())
                .creator(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                .build());

        participantMongoRepository.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(new ArrayList<>(java.util.List.of(
                        ParticipantItem.builder()
                                .participantId(1)
                                .user(UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName("testuser").build())
                                .side("FOR")
                                .role("PARTICIPANT")
                                .status("ACCEPTED")
                                .createdAt(Instant.now())
                                .build()
                )))
                .events(new ArrayList<>())
                .build());
    }

    @Test
    void addArgument_byParticipant_returns200() throws Exception {
        var user = saveUser();
        setupLiveSessionAndParticipant(1, user.getId());

        var request = new ArgumentCreateRequest("My argument content", null);

        mockMvc.perform(post("/debates/1/argument")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("My argument content"))
                .andExpect(jsonPath("$.side").value("FOR"));
    }

    @Test
    void addArgument_byNonParticipant_returns403() throws Exception {
        var user = saveUser();
        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");

        setupLiveSessionAndParticipant(1, user.getId());

        var request = new ArgumentCreateRequest("Hack argument", null);

        mockMvc.perform(post("/debates/1/argument")
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void addArgument_inDraftDebate_returns403() throws Exception {
        var user = saveUser();

        sessionMongoRepository.save(DebateSessionDocument.builder()
                .debateId(1)
                .title("Draft Debate")
                .slug("draft-debate")
                .topic("Topic")
                .status("DRAFT")
                .format("FREE_FOR_ALL")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(10)
                .tags(new ArrayList<>())
                .creator(UserEmbed.builder().userId(user.getId()).firstName("Test").lastName("User").userName("testuser").build())
                .build());

        var request = new ArgumentCreateRequest("Argument in draft", null);

        mockMvc.perform(post("/debates/1/argument")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateArgument_byOwner_returns200() throws Exception {
        var user = saveUser();
        setupLiveSessionAndParticipant(1, user.getId());

        var createRequest = new ArgumentCreateRequest("Original content", null);
        var result = mockMvc.perform(post("/debates/1/argument")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(createRequest)))
                .andExpect(status().isOk())
                .andReturn();

        var response = result.getResponse().getContentAsString();
        var argId = objectMapper.readTree(response).get("argumentId").asText();

        var updateRequest = new ArgumentUpdateRequest("Updated content", null);
        mockMvc.perform(put("/debates/1/argument/" + argId)
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated content"));
    }

    @Test
    void addReaction_byParticipant_returns200() throws Exception {
        var user = saveUser();
        setupLiveSessionAndParticipant(1, user.getId());

        var createRequest = new ArgumentCreateRequest("React to this", null);
        var result = mockMvc.perform(post("/debates/1/argument")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(createRequest)))
                .andExpect(status().isOk())
                .andReturn();

        var response = result.getResponse().getContentAsString();
        var argId = objectMapper.readTree(response).get("argumentId").asText();

        var reactionRequest = new ReactionRequest(ReactionType.THUMBS_UP);

        mockMvc.perform(post("/debates/1/argument/" + argId + "/react")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(reactionRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("THUMBS_UP"))
                .andExpect(jsonPath("$.argumentId").value(argId));
    }

    @Test
    void addArgument_byObserver_returns403() throws Exception {
        var user = saveUser();

        sessionMongoRepository.save(DebateSessionDocument.builder()
                .debateId(1)
                .title("Observer Test")
                .slug("observer-test")
                .topic("Topic")
                .status("LIVE")
                .format("FREE_FOR_ALL")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(10)
                .tags(new ArrayList<>())
                .creator(UserEmbed.builder().userId(999).firstName("Other").lastName("User").userName("other").build())
                .build());

        participantMongoRepository.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(1).build())
                .participants(new ArrayList<>(java.util.List.of(
                        ParticipantItem.builder()
                                .participantId(1)
                                .user(UserEmbed.builder().userId(user.getId()).firstName("Test").lastName("User").userName("testuser").build())
                                .side(null)
                                .role("OBSERVER")
                                .status("ACCEPTED")
                                .createdAt(Instant.now())
                                .build()
                )))
                .events(new ArrayList<>())
                .build());

        var request = new ArgumentCreateRequest("Observer trying to argue", null);

        mockMvc.perform(post("/debates/1/argument")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void addReaction_byNonParticipant_returns403() throws Exception {
        var user = saveUser();
        setupLiveSessionAndParticipant(1, user.getId());

        var argRequest = new ArgumentCreateRequest("React source", null);
        var argResult = mockMvc.perform(post("/debates/1/argument")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(argRequest)))
                .andExpect(status().isOk())
                .andReturn();

        var argId = objectMapper.readTree(argResult.getResponse().getContentAsString()).get("argumentId").asText();

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        var reactionRequest = new ReactionRequest(ReactionType.THUMBS_UP);

        mockMvc.perform(post("/debates/1/argument/" + argId + "/react")
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(reactionRequest)))
                .andExpect(status().isForbidden());
    }
}
