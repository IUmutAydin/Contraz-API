package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateQueryControllerIT extends BaseIT {

    private void insertSession(int debateId, String title, String status, String visibility) {
        sessionMongoRepository.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title(title)
                .slug(title.toLowerCase().replace(" ", "-"))
                .topic("Topic")
                .status(status)
                .format("FREE_FOR_ALL")
                .visibility(visibility)
                .language("tr")
                .maxParticipants(10)
                .tags(List.of("test"))
                .creator(UserEmbed.builder()
                        .userId(1)
                        .firstName("Test")
                        .lastName("User")
                        .userName("testuser")
                        .build())
                .build());
    }

    private void insertParticipant(int debateId, int userId, String status) {
        participantMongoRepository.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(new ArrayList<>(List.of(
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
    void listDebateSessions_returnsPaginated() throws Exception {
        var user = saveUser();
        insertSession(1, "Debate One", "DRAFT", "PUBLIC");
        insertSession(2, "Debate Two", "LIVE", "PUBLIC");

        mockMvc.perform(get("/debates")
                        .header("Authorization", authToken(user))
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void listDebateSessions_filterByStatus() throws Exception {
        var user = saveUser();
        insertSession(1, "Draft Debate", "DRAFT", "PUBLIC");
        insertSession(2, "Live Debate", "LIVE", "PUBLIC");

        mockMvc.perform(get("/debates")
                        .header("Authorization", authToken(user))
                        .param("status", "LIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Live Debate"));
    }

    @Test
    void getDebateDetail_returns200() throws Exception {
        var user = saveUser();
        insertSession(1, "Detail Debate", "DRAFT", "PUBLIC");

        mockMvc.perform(get("/debates/1")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Detail Debate"))
                .andExpect(jsonPath("$.debateId").value(1));
    }

    @Test
    void getDebateDetail_nonExistent_returns404() throws Exception {
        var user = saveUser();

        mockMvc.perform(get("/debates/99999")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isNotFound());
    }

    @Test
    void getDebateDetail_inviteOnlyByStranger_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(get("/debates/1")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getDebateDetail_inviteOnlyByParticipant_returns200() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");
        insertParticipant(1, user.getId(), "ACCEPTED");

        mockMvc.perform(get("/debates/1")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Private Debate"));
    }

    @Test
    void getArguments_inviteOnlyByStranger_returns403() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(get("/debates/1/arguments")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getChat_inviteOnlyByStranger_returns403() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(get("/debates/1/chat")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getParticipants_inviteOnlyByStranger_returns403() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(get("/debates/1/participants")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getVotes_inviteOnlyByStranger_returns403() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(get("/debates/1/votes")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getArguments_inviteOnlyByParticipant_returns200() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");
        insertParticipant(1, user.getId(), "ACCEPTED");

        mockMvc.perform(get("/debates/1/arguments")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());
    }

    @Test
    void getChat_inviteOnlyByParticipant_returns200() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");
        insertParticipant(1, user.getId(), "ACCEPTED");

        mockMvc.perform(get("/debates/1/chat")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());
    }

    @Test
    void getParticipants_inviteOnlyByParticipant_returns200() throws Exception {
        var user = saveUser();
        insertSession(1, "Private Debate", "LIVE", "INVITE_ONLY");
        insertParticipant(1, user.getId(), "ACCEPTED");

        mockMvc.perform(get("/debates/1/participants")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());
    }
}
