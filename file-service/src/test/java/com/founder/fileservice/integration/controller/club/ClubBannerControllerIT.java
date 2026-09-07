package com.founder.fileservice.integration.controller.club;

import com.founder.fileservice.config.BaseIT;
import com.founder.fileservice.dto.request.club.ClubBannerUploadRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import software.amazon.awssdk.services.s3.S3Client;

import java.net.HttpURLConnection;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ClubBannerControllerIT extends BaseIT {

    private static final String PROFILES_BUCKET = "debate-app-profiles";
    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    @org.springframework.beans.factory.annotation.Autowired
    private S3Client s3Client;

    @Test
    void uploadClubBanner_manager_createsPendingMetadataAndUploadUrl() throws Exception {
        seedMembership(7, 1, "CREATOR", "ACCEPTED");

        var result = mockMvc.perform(post("/files/clubs/7/banner")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ClubBannerUploadRequest("banner.png", "image/png", 512L))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.uploadUrl").isNotEmpty())
                .andExpect(jsonPath("$.cacheControl").value(CACHE_CONTROL))
                .andReturn();

        int fileId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM club_banner_metadata WHERE id = ?", String.class, fileId))
                .isEqualTo("PENDING");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT club_id FROM club_banner_metadata WHERE id = ?", Integer.class, fileId))
                .isEqualTo(7);
    }

    @Test
    void uploadClubBanner_nonManager_returnsForbidden() throws Exception {
        seedMembership(7, 2, "MEMBER", "ACCEPTED");

        mockMvc.perform(post("/files/clubs/7/banner")
                        .headers(authHeaders(2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ClubBannerUploadRequest("banner.png", "image/png", 512L))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CLUB_ACCESS_FORBIDDEN"));
    }

    @Test
    void uploadClubBanner_confirmAfterUpload_completesAndPublishesEvent() throws Exception {
        seedMembership(7, 1, "MODERATOR", "ACCEPTED");
        var upload = requestUpload(7, 1);
        uploadToMinio(upload.get("uploadUrl").asText(), new byte[512], "image/png");

        mockMvc.perform(post("/files/clubs/7/banner/{fileId}/confirm", upload.get("id").asInt())
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bannerUrl").isNotEmpty());

        int fileId = upload.get("id").asInt();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM club_banner_metadata WHERE id = ?", String.class, fileId))
                .isEqualTo("COMPLETED");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '7' AND payload_type LIKE '%ClubBannerUploadedEvent'",
                Integer.class))
                .isEqualTo(1);
    }

    @Test
    void uploadClubBanner_confirmBeforeUpload_returnsNotFoundAndRemainsPending() throws Exception {
        seedMembership(7, 1, "CREATOR", "ACCEPTED");
        var upload = requestUpload(7, 1);

        mockMvc.perform(post("/files/clubs/7/banner/{fileId}/confirm", upload.get("id").asInt())
                        .headers(authHeaders(1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FILE_NOT_FOUND"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM club_banner_metadata WHERE id = ?", String.class, upload.get("id").asInt()))
                .isEqualTo("PENDING");
    }

    @Test
    void uploadClubBanner_replace_reusesRowAndObjectKey() throws Exception {
        seedMembership(7, 1, "CREATOR", "ACCEPTED");

        var firstUpload = requestUpload(7, 1);
        var firstContent = new byte[512];
        firstContent[0] = 1;
        uploadToMinio(firstUpload.get("uploadUrl").asText(), firstContent, "image/png");
        var firstConfirm = mockMvc.perform(post("/files/clubs/7/banner/{fileId}/confirm", firstUpload.get("id").asInt())
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andReturn();
        String firstUrl = objectMapper.readTree(firstConfirm.getResponse().getContentAsString())
                .get("bannerUrl").asText();
        int fileId = firstUpload.get("id").asInt();
        String firstKey = jdbcTemplate.queryForObject(
                "SELECT object_key FROM club_banner_metadata WHERE id = ?", String.class, fileId);

        var secondUpload = requestUpload(7, 1);
        assertThat(secondUpload.get("id").asInt()).isEqualTo(fileId);
        var secondContent = new byte[512];
        secondContent[0] = 4;
        uploadToMinio(secondUpload.get("uploadUrl").asText(), secondContent, "image/png");
        var secondConfirm = mockMvc.perform(post("/files/clubs/7/banner/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andReturn();

        String secondUrl = objectMapper.readTree(secondConfirm.getResponse().getContentAsString())
                .get("bannerUrl").asText();
        String secondKey = jdbcTemplate.queryForObject(
                "SELECT object_key FROM club_banner_metadata WHERE id = ?", String.class, fileId);

        assertThat(firstKey).isEqualTo("clubs/7/banner");
        assertThat(secondKey).isEqualTo(firstKey);
        assertThat(URI.create(firstUrl).getPath()).isEqualTo(URI.create(secondUrl).getPath());
        assertThat(firstUrl).isNotEqualTo(secondUrl);
        assertThat(secondUrl).contains("v=");
        assertThat(s3Client.getObject(request -> request.bucket(PROFILES_BUCKET).key(secondKey)).readAllBytes())
                .containsExactly(secondContent);
        assertThat(s3Client.headObject(request -> request
                .bucket(PROFILES_BUCKET)
                .key(secondKey)).cacheControl()).isEqualTo(CACHE_CONTROL);
    }

    @Test
    void deleteClubBanner_marksRowDeletedAndAllowsReuse() throws Exception {
        seedMembership(7, 1, "CREATOR", "ACCEPTED");
        var upload = requestUpload(7, 1);
        uploadToMinio(upload.get("uploadUrl").asText(), new byte[512], "image/png");
        mockMvc.perform(post("/files/clubs/7/banner/{fileId}/confirm", upload.get("id").asInt())
                        .headers(authHeaders(1)))
                .andExpect(status().isOk());

        int fileId = upload.get("id").asInt();
        String objectKey = jdbcTemplate.queryForObject(
                "SELECT object_key FROM club_banner_metadata WHERE id = ?", String.class, fileId);

        mockMvc.perform(delete("/files/clubs/7/banner")
                        .headers(authHeaders(1)))
                .andExpect(status().isNoContent());

        var deleted = jdbcTemplate.queryForMap(
                "SELECT status, deleted FROM club_banner_metadata WHERE id = ?", fileId);
        assertThat(deleted.get("status").toString()).isEqualTo("DELETED");
        assertThat(deleted.get("deleted")).isEqualTo(true);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE payload_type LIKE '%ClubBannerDeletedEvent'", Integer.class))
                .isEqualTo(1);
        assertThatThrownBy(() -> s3Client.headObject(request -> request
                .bucket(PROFILES_BUCKET)
                .key(objectKey))).isInstanceOf(Exception.class);

        var reupload = requestUpload(7, 1);
        assertThat(reupload.get("id").asInt()).isEqualTo(fileId);
        uploadToMinio(reupload.get("uploadUrl").asText(), new byte[512], "image/png");
        mockMvc.perform(post("/files/clubs/7/banner/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT object_key FROM club_banner_metadata WHERE id = ?", String.class, fileId))
                .isEqualTo(objectKey);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted FROM club_banner_metadata WHERE id = ?", Boolean.class, fileId))
                .isFalse();
    }

    private HttpHeaders authHeaders(Integer userId) {
        var headers = new HttpHeaders();
        headers.set("X-Gateway-Secret", GATEWAY_SECRET);
        headers.set("X-User-Id", userId.toString());
        headers.set("X-User-Email", "user" + userId + "@test.com");
        headers.set("X-User-Roles", "USER");
        return headers;
    }

    private com.fasterxml.jackson.databind.JsonNode requestUpload(Integer clubId, Integer userId) throws Exception {
        var result = mockMvc.perform(post("/files/clubs/{clubId}/banner", clubId)
                        .headers(authHeaders(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ClubBannerUploadRequest("banner.png", "image/png", 512L))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void uploadToMinio(String presignedUrl, byte[] content, String contentType) throws Exception {
        var connection = (HttpURLConnection) URI.create(presignedUrl).toURL().openConnection();
        connection.setDoOutput(true);
        connection.setRequestMethod("PUT");
        connection.setRequestProperty("Content-Type", contentType);
        connection.setRequestProperty("Cache-Control", CACHE_CONTROL);
        try (var outputStream = connection.getOutputStream()) {
            outputStream.write(content);
        }
        assertThat(connection.getResponseCode()).isEqualTo(200);
    }

    private void seedMembership(Integer clubId, Integer userId, String role, String status) {
        jdbcTemplate.update("""
                INSERT INTO club_membership_access (club_id, user_id, role, status, created_at)
                VALUES (?, ?, ?, ?, NOW())
                """, clubId, userId, role, status);
    }

}
