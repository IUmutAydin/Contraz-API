package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateControllerIT extends BaseIT {

    private String createDebateJson() {
        return """
                {"title":"Test Debate","topic":"Test Topic","format":"FREE_FOR_ALL","visibility":"PUBLIC","tags":["test"]}
                """;
    }

    @Test
    void create_withValidRequest_returns200() throws Exception {
        var user = saveUser();

        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Debate"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.creatorId").value(user.getId()));

        assertThat(debateRepository.count()).isEqualTo(1);
    }

    @Test
    void create_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_withScheduledAt_setsStatusScheduled() throws Exception {
        var user = saveUser();
        var json = """
                {"title":"Scheduled Debate","topic":"Topic","format":"FREE_FOR_ALL","scheduledAt":"2030-01-01T00:00:00Z"}
                """;

        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    void update_withValidRequest_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        var request = new DebateUpdateRequest("Updated Title", "Updated Topic", "desc",
                DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC, "en", 4, null, 90,
                null, null, List.of("test"), 5);

        mockMvc.perform(put("/debates/" + debate.getId())
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Title"))
                .andExpect(jsonPath("$.format").value("ONE_VS_ONE"));
    }

    @Test
    void update_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isOk());

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        var debate = debateRepository.findAll().getFirst();
        var request = new DebateUpdateRequest("Hack", "Hack", null,
                DebateFormat.FREE_FOR_ALL, DebateVisibility.PUBLIC, "tr", 2, null, 60,
                null, null, null, null);

        mockMvc.perform(put("/debates/" + debate.getId())
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void patch_partialUpdate_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        var request = new DebatePatchRequest("Patched Title", null, null, null, null, null, null, null, null, null, null, null, null);

        mockMvc.perform(patch("/debates/" + debate.getId())
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Patched Title"));
    }

    @Test
    void delete_byCreator_returns204() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();

        mockMvc.perform(delete("/debates/" + debate.getId())
                        .header("Authorization", authToken(user)))
                .andExpect(status().isNoContent());

        assertThat(debateRepository.findByIdAndDeletedFalse(debate.getId())).isEmpty();
        assertThat(debateRepository.findById(debate.getId())).isPresent();
    }

    @Test
    void delete_nonExistentDebate_returns404() throws Exception {
        var user = saveUser();

        mockMvc.perform(delete("/debates/99999")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isOk());

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        var debate = debateRepository.findAll().getFirst();

        mockMvc.perform(delete("/debates/" + debate.getId())
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void patch_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createDebateJson()))
                .andExpect(status().isOk());

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        var debate = debateRepository.findAll().getFirst();
        var request = new DebatePatchRequest("Hacked Title", null, null, null, null, null, null, null, null, null, null, null, null);

        mockMvc.perform(patch("/debates/" + debate.getId())
                        .header("Authorization", authToken(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInviteOnlyVisibility_returns200() throws Exception {
        var user = saveUser();
        var json = """
                {"title":"Private Debate","topic":"Secret","format":"ONE_VS_ONE","visibility":"INVITE_ONLY"}
                """;

        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("INVITE_ONLY"));
    }
}
