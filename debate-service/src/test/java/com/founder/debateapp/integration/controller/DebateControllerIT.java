package com.founder.debateapp.integration.controller;

import com.founder.debateapp.config.BaseIT;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DebateControllerIT extends BaseIT {

    @Test
    void create_validRequest_returns200() throws Exception {
        var createJson = """
                {
                    "settings": {
                        "title": "Test Debate",
                        "description": "desc",
                        "format": "ONE_VS_ONE",
                        "visibility": "PUBLIC",
                        "language": "tr",
                        "maxParticipants": 2,
                        "scheduledAt": null,
                        "durationMinutes": 60,
                        "rules": null,
                        "tags": []
                    }
                }
                """;

        var result = mockMvc.perform(post("/debates")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Debate"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();

        var debateId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        var count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debates WHERE debate_id = ? AND deleted = false",
                Integer.class, debateId);
        assertThat(count).isEqualTo(1);

        var creatorCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM debate_participants WHERE debate_id = ? AND user_id = 1 AND role = 'CREATOR' AND status = 'ACCEPTED'",
                Integer.class, debateId);
        assertThat(creatorCount).isEqualTo(1);

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%DebateCreatedEvent'",
                Integer.class, String.valueOf(debateId));
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void create_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void update_draftDebate_owner_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (10, 'Original Title', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(10, "Original Title", "DRAFT", "PUBLIC");

        var updateJson = """
                {
                    "settings": {
                        "title": "Updated Title",
                        "description": "updated desc",
                        "format": "ONE_VS_ONE",
                        "visibility": "PUBLIC",
                        "language": "tr",
                        "maxParticipants": 2,
                        "scheduledAt": null,
                        "durationMinutes": 60,
                        "rules": null,
                        "tags": []
                    }
                }
                """;

        mockMvc.perform(put("/debates/10")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Title"));
    }

    @Test
    void update_notOwner_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (11, 'Owner Debate', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);

        var updateJson = """
                {
                    "settings": {
                        "title": "Updated Title",
                        "description": "desc",
                        "format": "ONE_VS_ONE",
                        "visibility": "PUBLIC",
                        "language": "tr",
                        "maxParticipants": 2,
                        "scheduledAt": null,
                        "durationMinutes": 60,
                        "rules": null,
                        "tags": []
                    }
                }
                """;

        mockMvc.perform(put("/debates/11")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-User-Email", "other@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(412));
    }

    @Test
    void delete_draftDebate_returns204() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (12, 'Delete Me', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);

        mockMvc.perform(delete("/debates/12")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNoContent());

        var deleted = jdbcTemplate.queryForObject(
                "SELECT deleted FROM debates WHERE debate_id = 12", Boolean.class);
        assertThat(deleted).isTrue();

        var outboxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = '12' AND payload_type LIKE '%DebateDeletedEvent'",
                Integer.class);
        assertThat(outboxCount).isEqualTo(1);
    }

    @Test
    void list_withStatusFilter_returnsFiltered() throws Exception {
        seedMongoSession(20, "Draft Debate A", "DRAFT", "PUBLIC");
        seedMongoSession(21, "Draft Debate B", "DRAFT", "PUBLIC");
        seedMongoSession(22, "Live Debate", "LIVE", "PUBLIC");

        mockMvc.perform(get("/debates")
                        .param("status", "DRAFT")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].status").value("DRAFT"))
                .andExpect(jsonPath("$.content[1].status").value("DRAFT"));
    }

    @Test
    void detail_existingDebate_returns200() throws Exception {
        seedMongoSession(30, "Detail Debate", "DRAFT", "PUBLIC");

        mockMvc.perform(get("/debates/30")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Detail Debate"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void patch_draftDebate_owner_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (13, 'Patchable Title', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(13, "Patchable Title", "DRAFT", "PUBLIC");

        var patchJson = """
                {
                    "settings": {
                        "title": "Patched Title",
                        "format": "TEAM"
                    }
                }
                """;

        mockMvc.perform(patch("/debates/13")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Patched Title"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void delete_notOwner_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (14, 'Not Yours', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(14, "Not Yours", "DRAFT", "PUBLIC");

        mockMvc.perform(delete("/debates/14")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-User-Email", "other@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(412));
    }

    @Test
    void detail_notFound_returns404() throws Exception {
        mockMvc.perform(get("/debates/9999")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void list_withVisibilityFilter_returnsFiltered() throws Exception {
        seedMongoSession(40, "Public Debate", "DRAFT", "PUBLIC");
        seedMongoSession(41, "Invite Only Debate", "DRAFT", "INVITE_ONLY");

        mockMvc.perform(get("/debates")
                        .param("visibility", "INVITE_ONLY")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].visibility").value("INVITE_ONLY"));
    }

    @Test
    void list_withFormatFilter_returnsFiltered() throws Exception {
        seedMongoSession(42, "OneVsOne", "DRAFT", "PUBLIC");
        seedMongoSession(43, "Team Debate", "DRAFT", "PUBLIC");

        var sessionDoc = DebateSessionDocument.builder()
                .debateId(43)
                .title("Team Debate")
                .status("DRAFT")
                .format("TEAM")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(4)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build();
        mongoTemplate.save(sessionDoc);

        mockMvc.perform(get("/debates")
                        .param("format", "TEAM")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].format").value("TEAM"));
    }

    @Test
    void list_withTagsFilter_returnsFiltered() throws Exception {
        var sessionDoc = DebateSessionDocument.builder()
                .debateId(44)
                .title("Tech Debate")
                .status("DRAFT")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(2)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of("tech", "ai"))
                .deleted(false)
                .build();
        mongoTemplate.save(sessionDoc);

        seedMongoSession(45, "No Tag Debate", "DRAFT", "PUBLIC");

        mockMvc.perform(get("/debates")
                        .param("tags", "tech")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].tags[0]").value("tech"));
    }

    @Test
    void list_withSearchFilter_returnsFiltered() throws Exception {
        seedMongoSession(46, "Climate Change", "DRAFT", "PUBLIC");
        seedMongoSession(47, "Space Exploration", "DRAFT", "PUBLIC");

        mockMvc.perform(get("/debates")
                        .param("search", "Climate")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Climate Change"));
    }

    @Test
    void patch_notOwner_returns403() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (15, 'Creator Only', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())
                """);
        seedMongoSession(15, "Creator Only", "DRAFT", "PUBLIC");

        var patchJson = """
                {
                    "settings": {
                        "title": "Hijacked Title"
                    }
                }
                """;

        mockMvc.perform(patch("/debates/15")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "99")
                        .header("X-User-Email", "other@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(412));
    }

    @Test
    void listTags_withSeedData_returns200WithTags() throws Exception {
        mockMvc.perform(get("/debates/tags")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(24))
                .andExpect(jsonPath("$[0].name").value("AI"))
                .andExpect(jsonPath("$[0].debateCount").value(0))
                .andExpect(jsonPath("$[1].name").value("Cinema"))
                .andExpect(jsonPath("$[23].name").value("Technology"));
    }

    @Test
    void listTags_withUsage_returnsCorrectCounts() throws Exception {
        jdbcTemplate.execute("INSERT INTO tags (name, usage_count, created_at) VALUES ('custom', 5, NOW())");

        mockMvc.perform(get("/debates/tags")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='custom')].debateCount").value(5));
    }

    @Test
    void listTags_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/debates/tags"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listTags_emptyTable_returnsEmptyList() throws Exception {
        jdbcTemplate.execute("DELETE FROM debate_tags");
        jdbcTemplate.execute("DELETE FROM tags");

        mockMvc.perform(get("/debates/tags")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private void seedMongoSession(Integer debateId, String title, String status, String visibility) {
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title(title)
                .status(status)
                .format("ONE_VS_ONE")
                .visibility(visibility)
                .language("tr")
                .maxParticipants(2)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build());
    }
}
