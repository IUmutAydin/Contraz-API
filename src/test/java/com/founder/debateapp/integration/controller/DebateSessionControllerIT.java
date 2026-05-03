package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.entity.debate.DebateStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateSessionControllerIT extends BaseIT {

    private int createDraftDebate() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Session Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());
        return debateRepository.findAll().getFirst().getId();
    }

    private int createAndStartDebate() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Live Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());
        return debate.getId();
    }

    @Test
    void start_byCreator_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Start Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();

        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("LIVE");
        assertThat(updated.getStartedAt()).isNotNull();
    }

    @Test
    void start_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Start Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");

        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void end_fromLive_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"End Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/end")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("COMPLETED");
        assertThat(updated.getEndedAt()).isNotNull();
    }

    @Test
    void end_fromDraft_returns400() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"End Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();

        mockMvc.perform(post("/debates/" + debate.getId() + "/end")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancel_fromDraft_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Cancel Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();

        mockMvc.perform(post("/debates/" + debate.getId() + "/cancel")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("CANCELLED");
    }

    @Test
    void end_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"End Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isOk());

        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");
        mockMvc.perform(post("/debates/" + debate.getId() + "/end")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void cancel_byNonCreator_returns403() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Cancel Test","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        var stranger = saveUser("stranger@test.com", "Stranger", "User", "stranger");

        mockMvc.perform(post("/debates/" + debate.getId() + "/cancel")
                        .header("Authorization", authToken(stranger)))
                .andExpect(status().isForbidden());
    }

    @Test
    void start_fromLive_returns400() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Double Start","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancel_fromLive_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Cancel Live","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/cancel")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("CANCELLED");
    }

    @Test
    void cancel_fromCompleted_returns400() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Cancel Completed","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/debates/" + debate.getId() + "/end")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/cancel")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void end_fromCompleted_returns400() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"End Completed","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/debates/" + debate.getId() + "/end")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/end")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void start_fromScheduled_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Scheduled","topic":"Topic","format":"FREE_FOR_ALL","scheduledAt":"2030-01-01T00:00:00Z"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        assertThat(debate.getStatus().name()).isEqualTo("SCHEDULED");

        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("LIVE");
    }

    @Test
    void cancel_fromScheduled_returns200() throws Exception {
        var user = saveUser();
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Scheduled","topic":"Topic","format":"FREE_FOR_ALL","scheduledAt":"2030-01-01T00:00:00Z"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();

        mockMvc.perform(post("/debates/" + debate.getId() + "/cancel")
                        .header("Authorization", authToken(user)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("CANCELLED");
    }

    @Test
    void start_byModerator_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Mod Start","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();

        var moderator = saveUser("mod@test.com", "Mod", "User", "moderator");
        mockMvc.perform(post("/debates/" + debate.getId() + "/join")
                        .header("Authorization", authToken(moderator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/moderator/" + moderator.getId())
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(moderator)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("LIVE");
    }

    @Test
    void end_byModerator_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Mod End","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();
        mockMvc.perform(post("/debates/" + debate.getId() + "/start")
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isOk());

        var moderator = saveUser("mod@test.com", "Mod", "User", "moderator");
        mockMvc.perform(post("/debates/" + debate.getId() + "/join")
                        .header("Authorization", authToken(moderator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/moderator/" + moderator.getId())
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/end")
                        .header("Authorization", authToken(moderator)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("COMPLETED");
    }

    @Test
    void cancel_byModerator_returns200() throws Exception {
        var creator = saveUser("creator@test.com", "Creator", "User", "creator");
        mockMvc.perform(post("/debates")
                        .header("Authorization", authToken(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Mod Cancel","topic":"Topic","format":"FREE_FOR_ALL"}
                                """))
                .andExpect(status().isOk());

        var debate = debateRepository.findAll().getFirst();

        var moderator = saveUser("mod@test.com", "Mod", "User", "moderator");
        mockMvc.perform(post("/debates/" + debate.getId() + "/join")
                        .header("Authorization", authToken(moderator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\":\"FOR\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/moderator/" + moderator.getId())
                        .header("Authorization", authToken(creator)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/debates/" + debate.getId() + "/cancel")
                        .header("Authorization", authToken(moderator)))
                .andExpect(status().isOk());

        var updated = debateRepository.findById(debate.getId()).orElseThrow();
        assertThat(updated.getStatus().name()).isEqualTo("CANCELLED");
    }
}
