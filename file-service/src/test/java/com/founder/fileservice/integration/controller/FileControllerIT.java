package com.founder.fileservice.integration.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.founder.fileservice.client.DebateClient;
import com.founder.fileservice.config.BaseIT;
import com.founder.fileservice.dto.request.DebateFileUploadRequest;
import com.founder.fileservice.dto.response.ParticipantResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.net.HttpURLConnection;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/*
@Import(FileControllerIT.MockDebateClientConfig.class)
class FileControllerIT extends BaseIT {

    private static final String PG_STATUS_PENDING = "PENDING";
    private static final String PG_STATUS_COMPLETED = "COMPLETED";
    private static final String PG_STATUS_FAILED = "FAILED";
    private static final String PG_STATUS_DELETED = "DELETED";

    @BeforeEach
    void resetMockDebateClient() {
        MockDebateClientConfig.reset();
    }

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

    private JsonNode requestUploadUrl(int debateId, String fileName, String contentType, int sizeBytes, Integer userId) throws Exception {
        var request = new DebateFileUploadRequest(debateId, fileName, contentType, (long) sizeBytes);
        var result = mockMvc.perform(post("/files/debates")
                        .headers(authHeaders(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private int requestUploadAndUploadToMinio(int debateId, String fileName, String contentType, int sizeBytes) throws Exception {
        var json = requestUploadUrl(debateId, fileName, contentType, sizeBytes, 1);
        int fileId = json.get("id").asInt();
        String uploadUrl = json.get("uploadUrl").asText();
        uploadToMinio(uploadUrl, new byte[sizeBytes], contentType);
        return fileId;
    }

    private int uploadConfirmDebateFile(int debateId, String fileName, String contentType, int sizeBytes) throws Exception {
        int fileId = requestUploadAndUploadToMinio(debateId, fileName, contentType, sizeBytes);
        mockMvc.perform(post("/files/debates/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk());
        return fileId;
    }

    @Test
    void uploadDebateFile_validRequest_returns201WithUploadUrl() throws Exception {
        var request = new DebateFileUploadRequest(1, "test.pdf", "application/pdf", 100L);

        var result = mockMvc.perform(post("/files/debates")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isCreated())
                .andReturn();

        var json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("id").asInt()).isPositive();
        assertThat(json.get("uploadUrl").asText()).isNotBlank();
        assertThat(json.get("status").asText()).isEqualTo("PENDING");
        assertThat(json.get("debateId").asInt()).isEqualTo(1);
        assertThat(json.get("originalName").asText()).isEqualTo("test.pdf");

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM file_metadata WHERE id = ?", String.class, json.get("id").asInt());
        assertThat(dbStatus).isEqualTo(PG_STATUS_PENDING);
    }

    @Test
    void uploadDebateFile_confirmAfterUpload_returnsDownloadUrl() throws Exception {
        int fileId = requestUploadAndUploadToMinio(1, "test.pdf", "application/pdf", 100);

        var result = mockMvc.perform(post("/files/debates/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andReturn();

        var json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(json.get("downloadUrl").asText()).isNotBlank();
        assertThat(json.get("id").asInt()).isEqualTo(fileId);

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM file_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_COMPLETED);

        Integer outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%FileUploadedEvent%'",
                Integer.class, String.valueOf(fileId));
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void uploadDebateFile_confirmWithoutUpload_returns404AndStatusRemainsPending() throws Exception {
        var json = requestUploadUrl(1, "test.pdf", "application/pdf", 100, 1);
        int fileId = json.get("id").asInt();

        mockMvc.perform(post("/files/debates/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isNotFound());

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM file_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_PENDING);
    }

    @Test
    void uploadDebateFile_alreadyConfirmed_returnsDownloadUrl() throws Exception {
        int fileId = requestUploadAndUploadToMinio(1, "test.pdf", "application/pdf", 100);

        mockMvc.perform(post("/files/debates/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.downloadUrl").isNotEmpty());

        mockMvc.perform(post("/files/debates/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.downloadUrl").isNotEmpty());

        Integer outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ?",
                Integer.class, String.valueOf(fileId));
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void deleteDebateFile_owner_succeeds() throws Exception {
        int fileId = uploadConfirmDebateFile(1, "test.pdf", "application/pdf", 100);

        mockMvc.perform(delete("/files/debates/{fileId}", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isNoContent());

        Boolean deleted = jdbcTemplate.queryForObject(
                "SELECT deleted FROM file_metadata WHERE id = ?", Boolean.class, fileId);
        assertThat(deleted).isTrue();

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM file_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_DELETED);

        Integer outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%FileDeletedEvent%'",
                Integer.class, String.valueOf(fileId));
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void deleteDebateFile_notOwner_returns403() throws Exception {
        int fileId = uploadConfirmDebateFile(1, "test.pdf", "application/pdf", 100);

        mockMvc.perform(delete("/files/debates/{fileId}", fileId)
                        .headers(authHeaders(2)))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteDebateFile_notFound_returns404() throws Exception {
        mockMvc.perform(delete("/files/debates/999")
                        .headers(authHeaders(1)))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploadDebateFile_withoutAuth_returns401() throws Exception {
        var request = new DebateFileUploadRequest(1, "test.pdf", "application/pdf", 100L);

        mockMvc.perform(post("/files/debates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadDebateFile_invalidExtension_returns415() throws Exception {
        var request = new DebateFileUploadRequest(1, "malware.exe", "application/octet-stream", 100L);

        mockMvc.perform(post("/files/debates")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void uploadDebateFile_invalidMimeType_returns415() throws Exception {
        var request = new DebateFileUploadRequest(1, "test.pdf", "application/x-msdownload", 100L);

        mockMvc.perform(post("/files/debates")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void uploadDebateFile_exceedsMaxSize_returns413() throws Exception {
        var request = new DebateFileUploadRequest(1, "test.pdf", "application/pdf", 52428801L);

        mockMvc.perform(post("/files/debates")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().is(413));
    }

    @Test
    void uploadDebateFile_nullFields_returns400() throws Exception {
        mockMvc.perform(post("/files/debates")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void confirmDebateFile_notParticipant_returns403() throws Exception {
        int fileId = requestUploadAndUploadToMinio(1, "test.pdf", "application/pdf", 100);

        MockDebateClientConfig.put(999, null);

        mockMvc.perform(post("/files/debates/{fileId}/confirm", fileId)
                        .headers(authHeaders(999)))
                .andExpect(status().isForbidden());
    }

    @Test
    void uploadDebateFile_fullRoundTrip_uploadConfirmDownloadVerify() throws Exception {
        var content = new byte[256];
        for (int i = 0; i < content.length; i++) {
            content[i] = (byte) i;
        }

        var json = requestUploadUrl(1, "test.pdf", "application/pdf", content.length, 1);
        int fileId = json.get("id").asInt();
        String uploadUrl = json.get("uploadUrl").asText();

        uploadToMinio(uploadUrl, content, "application/pdf");

        var confirmResult = mockMvc.perform(post("/files/debates/{fileId}/confirm", fileId)
                        .headers(authHeaders(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();

        var confirmJson = objectMapper.readTree(confirmResult.getResponse().getContentAsString());
        String downloadUrl = confirmJson.get("downloadUrl").asText();

        byte[] downloaded = downloadFromMinio(downloadUrl);
        assertThat(downloaded).containsExactly(content);

        String dbStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM file_metadata WHERE id = ?", String.class, fileId);
        assertThat(dbStatus).isEqualTo(PG_STATUS_COMPLETED);

        Integer outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%FileUploadedEvent%'",
                Integer.class, String.valueOf(fileId));
        assertThat(outboxCount).isEqualTo(1);
    }

    @TestConfiguration
    static class MockDebateClientConfig {

        private static final Map<Integer, ParticipantResponse> overrides = new HashMap<>();

        static void reset() {
            overrides.clear();
        }

        static void put(Integer userId, ParticipantResponse response) {
            overrides.put(userId, response);
        }

        @Bean
        @Primary
        DebateClient debateClient() {
            return new DebateClient(null) {
                @Override
                public ParticipantResponse getParticipant(Integer debateId, Integer userId) {
                    if (overrides.containsKey(userId)) {
                        return overrides.get(userId);
                    }
                    return ParticipantResponse.builder()
                            .id(1)
                            .role("CREATOR")
                            .status("ACCEPTED")
                            .side("FOR")
                            .user(ParticipantResponse.UserInfo.builder()
                                    .userId(userId)
                                    .build())
                            .build();
                }
            };
        }
    }
}
*/
