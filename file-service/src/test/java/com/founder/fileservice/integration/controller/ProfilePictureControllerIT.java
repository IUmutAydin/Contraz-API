package com.founder.fileservice.integration.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.founder.fileservice.config.BaseIT;
import com.founder.fileservice.dto.request.ProfilePictureUploadRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.net.HttpURLConnection;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfilePictureControllerIT extends BaseIT {

    private static final String PG_STATUS_COMPLETED = "COMPLETED";
    private static final String PG_STATUS_DELETED = "DELETED";

    private HttpHeaders authHeaders(Integer userId) {
        var headers = new HttpHeaders();
        headers.set("X-Gateway-Secret", GATEWAY_SECRET);
        headers.set("X-User-Id", userId.toString());
        headers.set("X-User-Email", "test@test.com");
        headers.set("X-User-Roles", "USER");
        return headers;
    }

    private void uploadToMinio(String presignedUrl, byte[] content, String contentType) throws Exception {
        var url = URI.create(presignedUrl).toURL();
        var conn = (HttpURLConnection) url.openConnection();
        conn.setDoOutput(true);
        conn.setRequestMethod("PUT");
        conn.setRequestProperty("Content-Type", contentType);
        conn.getOutputStream().write(content);
        conn.getOutputStream().flush();
        assertThat(conn.getResponseCode()).isEqualTo(200);
    }

    private byte[] downloadFromMinio(String presignedUrl) throws Exception {
        var url = URI.create(presignedUrl).toURL();
        var conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        assertThat(conn.getResponseCode()).isEqualTo(200);
        return conn.getInputStream().readAllBytes();
    }

    private int requestProfileUploadAndConfirm(String fileName, String contentType, int sizeBytes) throws Exception {
        var request = new ProfilePictureUploadRequest(fileName, contentType, (long) sizeBytes);

        var result = mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andReturn();

        var json = objectMapper.readTree(result.getResponse().getContentAsString());
        int fileId = json.get("id").asInt();
        String uploadUrl = json.get("uploadUrl").asText();
        uploadToMinio(uploadUrl, new byte[sizeBytes], contentType);

        mockMvc.perform(post("/files/profile-pictures/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk());

        return fileId;
    }

    @Test
    void uploadProfilePicture_validPng_returns201WithUploadUrl() throws Exception {
        var request = new ProfilePictureUploadRequest("avatar.png", "image/png", 5000L);

        var result = mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andReturn();

        var json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("id").asInt()).isPositive();
        assertThat(json.get("uploadUrl").asText()).isNotBlank();
        assertThat(json.get("status").asText()).isEqualTo("PENDING");
    }

    @Test
    void uploadProfilePicture_confirmAfterUpload_returnsDownloadUrl() throws Exception {
        var request = new ProfilePictureUploadRequest("avatar.png", "image/png", 5000L);

        var uploadResult = mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andReturn();

        var uploadJson = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
        int fileId = uploadJson.get("id").asInt();
        String uploadUrl = uploadJson.get("uploadUrl").asText();

        uploadToMinio(uploadUrl, new byte[5000], "image/png");

        var confirmResult = mockMvc.perform(post("/files/profile-pictures/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andReturn();

        var confirmJson = objectMapper.readTree(confirmResult.getResponse().getContentAsString());
        assertThat(confirmJson.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(confirmJson.get("downloadUrl").asText()).isNotBlank();
        assertThat(confirmJson.get("id").asInt()).isEqualTo(fileId);

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM profile_picture_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_COMPLETED);
    }

    @Test
    void uploadProfilePicture_confirmWithoutUpload_returns404AndStatusRemainsPending() throws Exception {
        var request = new ProfilePictureUploadRequest("avatar.png", "image/png", 5000L);

        var result = mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andReturn();

        var json = objectMapper.readTree(result.getResponse().getContentAsString());
        int fileId = json.get("id").asInt();

        mockMvc.perform(post("/files/profile-pictures/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isNotFound());

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM profile_picture_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo("PENDING");
    }

    @Test
    void uploadProfilePicture_delete_succeeds() throws Exception {
        int fileId = requestProfileUploadAndConfirm("avatar.png", "image/png", 5000);

        mockMvc.perform(delete("/files/profile-pictures/{fileId}", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isNoContent());

        Boolean deleted = jdbcTemplate.queryForObject(
                "SELECT deleted FROM profile_picture_metadata WHERE id = ?", Boolean.class, fileId);
        assertThat(deleted).isTrue();

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM profile_picture_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_DELETED);
    }

    @Test
    void uploadProfilePicture_deleteNotOwner_returns403() throws Exception {
        int fileId = requestProfileUploadAndConfirm("avatar.png", "image/png", 5000);

        mockMvc.perform(delete("/files/profile-pictures/{fileId}", fileId)
                        .headers(authHeaders(2)))
                .andExpect(status().isForbidden());
    }

    @Test
    void uploadProfilePicture_nonImage_returns415() throws Exception {
        var request = new ProfilePictureUploadRequest("doc.pdf", "application/pdf", 5000L);

        mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void uploadProfilePicture_validJpeg_returns201() throws Exception {
        var request = new ProfilePictureUploadRequest("photo.jpg", "image/jpeg", 5000L);

        mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadUrl").isNotEmpty());
    }

    @Test
    void uploadProfilePicture_validGif_returns201() throws Exception {
        var request = new ProfilePictureUploadRequest("anim.gif", "image/gif", 5000L);

        mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadUrl").isNotEmpty());
    }

    @Test
    void uploadProfilePicture_validWebp_returns201() throws Exception {
        var request = new ProfilePictureUploadRequest("photo.webp", "image/webp", 5000L);

        mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploadUrl").isNotEmpty());
    }

    @Test
    void uploadProfilePicture_withoutAuth_returns401() throws Exception {
        var request = new ProfilePictureUploadRequest("avatar.png", "image/png", 5000L);

        mockMvc.perform(post("/files/profile-pictures")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadProfilePicture_exceedsMaxSize_returns413() throws Exception {
        var request = new ProfilePictureUploadRequest("avatar.png", "image/png", 52428801L);

        mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().is(413));
    }

    @Test
    void uploadProfilePicture_deleteNotFound_returns404() throws Exception {
        mockMvc.perform(delete("/files/profile-pictures/999")
                        .headers(authHeaders(1)))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadProfilePicture_fullRoundTrip_uploadConfirmDownloadVerify() throws Exception {
        var content = new byte[512];
        for (int i = 0; i < content.length; i++) {
            content[i] = (byte) (i % 256);
        }

        var request = new ProfilePictureUploadRequest("avatar.png", "image/png", (long) content.length);
        var uploadResult = mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andReturn();

        var uploadJson = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
        int fileId = uploadJson.get("id").asInt();
        String uploadUrl = uploadJson.get("uploadUrl").asText();

        uploadToMinio(uploadUrl, content, "image/png");

        var confirmResult = mockMvc.perform(post("/files/profile-pictures/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andReturn();

        var confirmJson = objectMapper.readTree(confirmResult.getResponse().getContentAsString());
        String downloadUrl = confirmJson.get("downloadUrl").asText();

        byte[] downloaded = downloadFromMinio(downloadUrl);
        assertThat(downloaded).containsExactly(content);

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM profile_picture_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_COMPLETED);
    }
}
