package com.founder.fileservice.integration.controller.club;

import com.founder.fileservice.config.BaseIT;
import com.founder.fileservice.dto.request.club.ClubBannerUploadRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.HttpURLConnection;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ClubBannerControllerIT extends BaseIT {

    private static final String PROFILES_BUCKET = "debate-app-profiles";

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
                .andExpect(jsonPath("$.code").value("504"));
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
                .andExpect(jsonPath("$.code").value("505"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM club_banner_metadata WHERE id = ?", String.class, upload.get("id").asInt()))
                .isEqualTo("PENDING");
    }

    @Test
    void uploadClubBanner_confirmNewBanner_softDeletesPreviousBanner() throws Exception {
        seedMembership(7, 1, "CREATOR", "ACCEPTED");
        seedPreviousBanner();
        s3Client.putObject(PutObjectRequest.builder()
                        .bucket(PROFILES_BUCKET)
                        .key("clubs/7/previous.png")
                        .contentType("image/png")
                        .build(), RequestBody.fromBytes(new byte[]{1, 2, 3}));

        var upload = requestUpload(7, 1);
        uploadToMinio(upload.get("uploadUrl").asText(), new byte[512], "image/png");

        mockMvc.perform(post("/files/clubs/7/banner/{fileId}/confirm", upload.get("id").asInt())
                        .headers(authHeaders(1)))
                .andExpect(status().isOk());

        var previous = jdbcTemplate.queryForMap(
                "SELECT status, deleted FROM club_banner_metadata WHERE id = 50");
        assertThat(previous.get("status").toString()).isEqualTo("DELETED");
        assertThat(previous.get("deleted")).isEqualTo(true);
        assertThatThrownBy(() -> s3Client.headObject(request -> request
                .bucket(PROFILES_BUCKET)
                .key("clubs/7/previous.png")))
                .isInstanceOf(Exception.class);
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

    private void seedPreviousBanner() {
        jdbcTemplate.update("""
                INSERT INTO club_banner_metadata
                    (id, club_id, uploaded_by_user_id, original_name, object_key,
                     content_type, size_bytes, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (50, 7, 1, 'previous.png', 'clubs/7/previous.png',
                        'image/png', 3, 'COMPLETED'::file_status, NOW())
                """);
    }
}
