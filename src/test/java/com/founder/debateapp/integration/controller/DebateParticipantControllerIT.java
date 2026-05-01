package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.ParticipantSide;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateParticipantControllerIT extends BaseIT {

    private int createPublicDebate(String token) throws Exception {
        mockMvc.perform(post("/debate")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Test","topic":"Topic","format":"FREE_FOR_ALL","visibility":"PUBLIC"}
                                """))
                .andExpect(status().isOk());
        return debateRepository.findAll().getFirst().getId();
    }

    private int createInviteOnlyDebate(String token) throws Exception {
        mockMvc.perform(post("/debate")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Private","topic":"Topic","format":"FREE_FOR_ALL","visibility":"INVITE_ONLY"}
                                """))
                .andExpect(status().isOk());
        return debateRepository.findAll().getFirst().getId();
    }

    @Test
    void join_publicDebate_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PARTICIPANT"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        assertThat(participantRepository.count()).isEqualTo(1);
    }

    @Test
    void join_alreadyParticipant_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void join_inviteOnlyDebate_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createInviteOnlyDebate(authToken(creator));

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void join_completedDebate_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var debate = debateRepository.findById(debateId).orElseThrow();
        debate.setStatus(DebateStatus.COMPLETED);
        debateRepository.save(debate);

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void join_cancelledDebate_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var debate = debateRepository.findById(debateId).orElseThrow();
        debate.setStatus(DebateStatus.CANCELLED);
        debateRepository.save(debate);

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void join_liveDebate_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        mockMvc.perform(post("/debates/" + debateId + "/start")
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isOk());

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"AGAINST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void invite_byCreator_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var target = saveUser("target@test.com", "Target", "User", "target");
        var request = new ParticipantInviteRequest(target.getId(), ParticipantSide.AGAINST);

        mockMvc.perform(post("/debates/" + debateId + "/invite")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVITED"));
    }

    @Test
    void invite_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        var target = saveUser("target@test.com", "Target", "User", "target");
        var request = new ParticipantInviteRequest(target.getId(), ParticipantSide.FOR);

        mockMvc.perform(post("/debates/" + debateId + "/invite")
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void invite_alreadyParticipant_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var target = saveUser("target@test.com", "Target", "User", "target");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(target))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        var request = new ParticipantInviteRequest(target.getId(), ParticipantSide.AGAINST);
        mockMvc.perform(post("/debates/" + debateId + "/invite")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void accept_invitation_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var invited = saveUser("invited@test.com", "Invited", "User", "invited");
        var request = new ParticipantInviteRequest(invited.getId(), ParticipantSide.AGAINST);
        mockMvc.perform(post("/debates/" + debateId + "/invite")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debateId + "/accept")
                        .header("Authorization", authToken(invited)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void accept_byWrongUser_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var invited = saveUser("invited@test.com", "Invited", "User", "invited");
        var request = new ParticipantInviteRequest(invited.getId(), ParticipantSide.AGAINST);
        mockMvc.perform(post("/debates/" + debateId + "/invite")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(post("/debates/" + debateId + "/accept")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void decline_invitation_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var invited = saveUser("invited@test.com", "Invited", "User", "invited");
        var request = new ParticipantInviteRequest(invited.getId(), ParticipantSide.AGAINST);
        mockMvc.perform(post("/debates/" + debateId + "/invite")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debateId + "/decline")
                        .header("Authorization", authToken(invited)))
                .andExpect(status().isOk());
    }

    @Test
    void leave_byParticipant_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debateId + "/leave")
                        .header("Authorization", authToken(joiner)))
                .andExpect(status().isOk());
    }

    @Test
    void leave_byCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        mockMvc.perform(post("/debates/" + debateId + "/leave")
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isForbidden());
    }

    @Test
    void kick_byCreator_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/debates/" + debateId + "/kick/" + joiner.getId())
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isOk());
    }

    @Test
    void kick_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createPublicDebate(authToken(creator));

        var joiner = saveUser("joiner@test.com", "Joiner", "User", "joiner");
        mockMvc.perform(post("/debates/" + debateId + "/join")
                        .header("Authorization", authToken(joiner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(delete("/debates/" + debateId + "/kick/" + joiner.getId())
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void invite_toInviteOnlyDebate_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        var debateId = createInviteOnlyDebate(authToken(creator));

        var target = saveUser("target@test.com", "Target", "User", "target");
        var request = new ParticipantInviteRequest(target.getId(), ParticipantSide.FOR);

        mockMvc.perform(post("/debates/" + debateId + "/invite")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INVITED"));
    }
}
