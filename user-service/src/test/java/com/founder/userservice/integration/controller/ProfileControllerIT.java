package com.founder.userservice.integration.controller;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.ProfileUpdateRequest;
import com.founder.userservice.repository.user.UserProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileControllerIT extends BaseIT {

    @Autowired
    UserProfileRepository userProfileRepository;

    @Test
    void getProfile_existingUser_returns200() throws Exception {
        var user = saveUser();

        mockMvc.perform(get("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()));
    }

    @Test
    void getProfile_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/user/me/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateProfile_setsBioAndLocation_returns200() throws Exception {
        var user = saveUser();
        var request = new ProfileUpdateRequest("Hello world", "MIT", null, "Istanbul");

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()))
                .andExpect(jsonPath("$.bio").value("Hello world"))
                .andExpect(jsonPath("$.education").value("MIT"))
                .andExpect(jsonPath("$.location").value("Istanbul"));

        var profile = userProfileRepository.findByUser_Id(user.getId()).orElseThrow();
        assertThat(profile.getBio()).isEqualTo("Hello world");
        assertThat(profile.getLocation()).isEqualTo("Istanbul");
    }

    @Test
    void updateProfile_partialUpdate_onlyBio_returns200() throws Exception {
        var user = saveUser();
        var first = new ProfileUpdateRequest("First bio", null, null, null);

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("First bio"));

        var second = new ProfileUpdateRequest("Second bio", null, null, null);

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(second)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Second bio"));
    }

    @Test
    void updateProfile_setsProfilePictureId_returns200() throws Exception {
        var user = saveUser();
        var request = new ProfileUpdateRequest(null, null, "pic-12345", null);

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profilePictureId").value("pic-12345"));
    }

    @Test
    void updateProfile_bioTooLong_returns400() throws Exception {
        var user = saveUser();
        var longBio = "a".repeat(501);
        var request = new ProfileUpdateRequest(longBio, null, null, null);

        mockMvc.perform(put("/user/me/profile")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Email", user.getEmail())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateProfile_withoutAuth_returns401() throws Exception {
        var request = new ProfileUpdateRequest("bio", null, null, null);

        mockMvc.perform(put("/user/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }
}
