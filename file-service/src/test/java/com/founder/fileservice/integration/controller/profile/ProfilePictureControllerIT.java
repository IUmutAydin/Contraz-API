package com.founder.fileservice.integration.controller.profile;

import com.founder.fileservice.config.BaseIT;
import com.founder.fileservice.dto.request.profile.ProfilePictureUploadRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;

import java.net.HttpURLConnection;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfilePictureControllerIT extends BaseIT {

    private static final String PG_STATUS_COMPLETED = "COMPLETED";

    @Autowired
    private S3Client s3Client;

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

    private byte[] downloadFromMinioWithCredentials(String bucket, String objectKey) throws Exception {
        var response = s3Client.getObject(GetObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .build());
        return response.readAllBytes();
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
    }

    @Test
    void uploadProfilePicture_confirmAfterUpload_returnsProfilePictureUrl() throws Exception {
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
        assertThat(confirmJson.get("profilePictureUrl").asText()).isNotBlank();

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
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("500"));

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM profile_picture_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo("PENDING");
    }

    @Test
    void uploadProfilePicture_nonImage_returns415() throws Exception {
        var request = new ProfilePictureUploadRequest("doc.pdf", "application/pdf", 5000L);

        mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("502"));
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
        var request = new ProfilePictureUploadRequest("avatar.png", "image/png", 5242881L);

        mockMvc.perform(post("/files/profile-pictures")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.code").value("501"));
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
        assertThat(confirmJson.get("profilePictureUrl").asText()).isNotBlank();

        String objectKey = jdbcTemplate.queryForObject(
                "SELECT object_key FROM profile_picture_metadata WHERE id = ?", String.class, fileId);
        byte[] downloaded = downloadFromMinioWithCredentials("debate-app-profiles", objectKey);
        assertThat(downloaded).containsExactly(content);

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM profile_picture_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_COMPLETED);
    }
}
