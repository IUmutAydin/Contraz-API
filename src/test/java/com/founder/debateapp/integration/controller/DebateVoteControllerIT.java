package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.ParticipantSide;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateVoteControllerIT extends BaseIT {

    private int createAndStartDebate() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Vote Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        debate.setStatus(DebateStatus.LIVE);
        debateRepository.save(debate);
        return debate.getId();
    }

    @Test
    void castVote_inLiveDebate_returns200() throws Exception {
        var debateId = createAndStartDebate();

        var voter = saveUser("voter@test.com", "Voter", "User", "voter");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());
        var request = new VoteRequest(ParticipantSide.FOR);

        mockMvc.perform(post("/debates/" + debateId + "/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());

        assertThat(voteRepository.count()).isEqualTo(1);
    }

    @Test
    void castVote_inDraftDebate_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Vote Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        var voter = saveUser("voter@test.com", "Voter", "User", "voter");
        var request = new VoteRequest(ParticipantSide.FOR);

        mockMvc.perform(post("/debates/" + debate.getId() + "/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void castVote_updateExisting_returns200() throws Exception {
        var debateId = createAndStartDebate();

        var voter = saveUser("voter@test.com", "Voter", "User", "voter");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debateId + "/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new VoteRequest(ParticipantSide.FOR))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debateId + "/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new VoteRequest(ParticipantSide.AGAINST))))
                .andExpect(status().isOk());

        assertThat(voteRepository.count()).isEqualTo(1);
        var vote = voteRepository.findAll().getFirst();
        assertThat(vote.getSide()).isEqualTo(ParticipantSide.AGAINST);
    }

    @Test
    void castVote_inCompletedDebate_returns403() throws Exception {
        var debateId = createAndStartDebate();

        var debate = debateRepository.findById(debateId).orElseThrow();
        debate.setStatus(DebateStatus.COMPLETED);
        debateRepository.save(debate);

        var voter = saveUser("voter@test.com", "Voter", "User", "voter");
        mockMvc.perform(post("/debates/" + debateId + "/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new VoteRequest(ParticipantSide.FOR))))
                .andExpect(status().isForbidden());
    }

    @Test
    void castVote_inCancelledDebate_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Vote Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        debate.setStatus(DebateStatus.CANCELLED);
        debateRepository.save(debate);

        var voter = saveUser("voter@test.com", "Voter", "User", "voter");
        mockMvc.perform(post("/debates/" + debate.getId() + "/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new VoteRequest(ParticipantSide.FOR))))
                .andExpect(status().isForbidden());
    }

    @Test
    void castVote_onNonExistentDebate_returns404() throws Exception {
        var voter = saveUser("voter@test.com", "Voter", "User", "voter");
        mockMvc.perform(post("/debates/99999/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new VoteRequest(ParticipantSide.FOR))))
                .andExpect(status().isNotFound());
    }

    @Test
    void castVote_nonParticipantCannotVote_returns403() throws Exception {
        var debateId = createAndStartDebate();

        var voter = saveUser("voter@test.com", "Voter", "User", "voter");
        mockMvc.perform(post("/debates/" + debateId + "/vote")
                        .header("Authorization", authToken(voter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new VoteRequest(ParticipantSide.FOR))))
                .andExpect(status().isForbidden());
    }
}
