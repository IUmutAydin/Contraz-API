package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ClubEmbed;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.social.BlockRelationDocument;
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
                .andExpect(jsonPath("$.businessErrorCode").value(405));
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
    void list_withClubId_returnsOnlyThatClubsDebates() throws Exception {
        seedMongoSession(70, "Club 7 Debate", "DRAFT", "PUBLIC", 1, 7);
        seedMongoSession(71, "Club 8 Debate", "DRAFT", "PUBLIC", 1, 8);

        mockMvc.perform(get("/debates")
                        .param("clubId", "7")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].debateId").value(70))
                .andExpect(jsonPath("$.content[0].club.clubId").value(7));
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
    void detail_privateDebate_creatorAfterLeaving_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (68, 'Private Creator Detail', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        seedMongoSession(68, "Private Creator Detail", "DRAFT", "INVITE_ONLY", 1);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (230, 68, 1, 'OBSERVER', 'CREATOR', 'LEFT', NOW())
                """);

        mockMvc.perform(get("/debates/68")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Private Creator Detail"))
                .andExpect(jsonPath("$.visibility").value("INVITE_ONLY"));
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
    void patch_draftDebate_creatorAfterLeaving_returns200() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (69, 'Creator Patch', 1, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NOW())
                """);
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (231, 69, 1, 'OBSERVER', 'CREATOR', 'LEFT', NOW())
                """);

        mockMvc.perform(patch("/debates/69")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "settings": {
                                        "title": "Creator Patch Updated"
                                    }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Creator Patch Updated"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void patch_limitFieldsRemoved_keepsExistingLimits() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, max_debaters, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (15, 'Limited Debate', 1, 'DRAFT', 'TEAM', 'PUBLIC', 'tr', 5, 10, NOW())
                """);
        seedMongoSession(15, "Limited Debate", "DRAFT", "PUBLIC");

        mockMvc.perform(patch("/debates/15")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "settings": {
                                        "title": "Limited Debate Patched"
                                    }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Limited Debate Patched"))
                .andExpect(jsonPath("$.maxParticipants").value(5))
                .andExpect(jsonPath("$.maxDebaters").value(10));
    }

    @Test
    void update_limitFieldsRemoved_keepsExistingLimits() throws Exception {
        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, max_debaters, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (16, 'Limited Update Debate', 1, 'DRAFT', 'TEAM', 'PUBLIC', 'tr', 5, 10, NOW())
                """);
        seedMongoSession(16, "Limited Update Debate", "DRAFT", "PUBLIC");

        mockMvc.perform(put("/debates/16")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "settings": {
                                        "title": "Limited Update Debate Renamed",
                                        "description": "desc",
                                        "format": "TEAM",
                                        "visibility": "PUBLIC",
                                        "language": "tr",
                                        "scheduledAt": null,
                                        "durationMinutes": 60,
                                        "rules": null,
                                        "tags": []
                                    }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Limited Update Debate Renamed"))
                .andExpect(jsonPath("$.maxParticipants").value(5))
                .andExpect(jsonPath("$.maxDebaters").value(10));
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
                .andExpect(jsonPath("$.businessErrorCode").value(405));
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
                .andExpect(jsonPath("$.businessErrorCode").value(405));
    }

    @Test
    void listTags_withSeedData_returns200WithTags() throws Exception {
        var tagNames = List.of("Technology", "AI", "Crypto", "Science", "Climate Change", "Politics",
                "Democracy", "Geopolitics", "Philosophy", "Ethics", "Religion", "Economy",
                "Markets", "Society", "Culture", "Law", "Education", "Health",
                "Mental Health", "Sports", "Football", "Entertainment", "Cinema", "History");
        for (var name : tagNames) {
            jdbcTemplate.update("INSERT INTO tags (name, usage_count, created_at) VALUES (?, 0, NOW()) ON CONFLICT (name) DO NOTHING", name);
        }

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

    @Test
    void list_withCreatorId_returnsOnlyThatCreatorsDebates() throws Exception {
        seedMongoSession(50, "Creator 1 A", "DRAFT", "PUBLIC", 1);
        seedMongoSession(51, "Creator 1 B", "DRAFT", "PUBLIC", 1);
        seedMongoSession(52, "Creator 2 Debate", "DRAFT", "PUBLIC", 2);

        mockMvc.perform(get("/debates")
                        .param("creatorId", "1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].creator.userId").value(1))
                .andExpect(jsonPath("$.content[1].creator.userId").value(1));
    }

    @Test
    void list_withCreatorId_noMatch_returnsEmptyPage() throws Exception {
        seedMongoSession(53, "Some Debate", "DRAFT", "PUBLIC", 1);

        mockMvc.perform(get("/debates")
                        .param("creatorId", "999")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void list_withCreatorIdAndOtherFilters_returnsFilteredCombination() throws Exception {
        seedMongoSession(54, "Creator 1 Draft OVO", "DRAFT", "PUBLIC", 1);
        seedMongoSession(55, "Creator 1 Live", "LIVE", "PUBLIC", 1);
        var teamDoc = DebateSessionDocument.builder()
                .debateId(56)
                .title("Creator 1 Draft TEAM")
                .status("DRAFT")
                .format("TEAM")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(4)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build();
        mongoTemplate.save(teamDoc);
        seedMongoSession(57, "Creator 2 Draft OVO", "DRAFT", "PUBLIC", 2);

        mockMvc.perform(get("/debates")
                        .param("creatorId", "1")
                        .param("status", "DRAFT")
                        .param("format", "ONE_VS_ONE")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Creator 1 Draft OVO"))
                .andExpect(jsonPath("$.content[0].creator.userId").value(1))
                .andExpect(jsonPath("$.content[0].status").value("DRAFT"))
                .andExpect(jsonPath("$.content[0].format").value("ONE_VS_ONE"));
    }

    @Test
    void list_withoutCreatorId_returnsAllDebates() throws Exception {
        seedMongoSession(58, "Creator 1 Debate", "DRAFT", "PUBLIC", 1);
        seedMongoSession(59, "Creator 2 Debate", "LIVE", "PUBLIC", 2);

        mockMvc.perform(get("/debates")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void list_archivedDebateByBlocker_excludesBlockedRequester() throws Exception {
        seedMongoSession(62, "Archived Blocker Debate", "COMPLETED", "PUBLIC", 1);
        seedMongoSession(63, "Archived Third Party Debate", "COMPLETED", "PUBLIC", 3);
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(2)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates")
                        .param("status", "COMPLETED")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "blocked@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].debateId").value(63));
    }

    @Test
    void detail_archivedDebateByBlocker_returns403ToBlockedRequester() throws Exception {
        seedMongoSession(64, "Archived Blocker Detail", "COMPLETED", "PUBLIC", 1);
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(2)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates/64")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "blocked@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(402));
    }

    @Test
    void detail_thirdPartyDebate_remainsVisibleWhenUsersAreBlocked() throws Exception {
        seedMongoSession(65, "Third Party Detail", "COMPLETED", "PUBLIC", 3);
        mongoTemplate.save(BlockRelationDocument.builder()
                .sourceUserId(1)
                .targetUserId(2)
                .occurredAt(Instant.now())
                .build());

        mockMvc.perform(get("/debates/65")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "2")
                        .header("X-User-Email", "blocked@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(65));
    }

    @Test
    void listParticipated_accepted_returnsDebates() throws Exception {
        seedMongoSession(60, "Accepted Debate", "DRAFT", "PUBLIC", 1);
        seedParticipantDocument(60, 1, "ACCEPTED");

        mockMvc.perform(get("/debates/participated")
                        .param("userId", "1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].debateId").value(60));
    }

    @Test
    void listParticipated_noParticipation_returnsEmptyPage() throws Exception {
        seedMongoSession(61, "Some Debate", "DRAFT", "PUBLIC", 1);

        mockMvc.perform(get("/debates/participated")
                        .param("userId", "99")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void listParticipated_pendingExcluded_returnsOnlyAccepted() throws Exception {
        seedMongoSession(62, "Pending Debate", "DRAFT", "PUBLIC", 1);
        seedMongoSession(63, "Accepted Debate", "DRAFT", "PUBLIC", 1);
        seedParticipantDocument(62, 1, "PENDING");
        seedParticipantDocument(63, 1, "ACCEPTED");

        mockMvc.perform(get("/debates/participated")
                        .param("userId", "1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].debateId").value(63));
    }

    @Test
    void listParticipated_declinedExcluded_returnsOnlyAccepted() throws Exception {
        seedMongoSession(64, "Declined Debate", "DRAFT", "PUBLIC", 1);
        seedMongoSession(65, "Accepted Debate", "DRAFT", "PUBLIC", 1);
        seedParticipantDocument(64, 1, "DECLINED");
        seedParticipantDocument(65, 1, "ACCEPTED");

        mockMvc.perform(get("/debates/participated")
                        .param("userId", "1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].debateId").value(65));
    }

    @Test
    void listParticipated_leftIncluded_returnsDebates() throws Exception {
        seedMongoSession(66, "Left Debate", "DRAFT", "PUBLIC", 1);
        seedParticipantDocument(66, 1, "LEFT");

        mockMvc.perform(get("/debates/participated")
                        .param("userId", "1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].debateId").value(66));
    }

    @Test
    void listParticipated_kickedIncluded_returnsDebates() throws Exception {
        seedMongoSession(67, "Kicked Debate", "DRAFT", "PUBLIC", 1);
        seedParticipantDocument(67, 1, "KICKED");

        mockMvc.perform(get("/debates/participated")
                        .param("userId", "1")
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].debateId").value(67));
    }

    private void seedMongoSession(Integer debateId, String title, String status, String visibility) {
        seedMongoSession(debateId, title, status, visibility, 1);
    }

    private void seedMongoSession(Integer debateId, String title, String status, String visibility, Integer creatorId) {
        seedMongoSession(debateId, title, status, visibility, creatorId, null);
    }

    private void seedMongoSession(Integer debateId, String title, String status, String visibility,
                                  Integer creatorId, Integer clubId) {
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title(title)
                .status(status)
                .format("ONE_VS_ONE")
                .visibility(visibility)
                .language("tr")
                .maxParticipants(2)
                .creator(UserEmbed.builder().userId(creatorId).firstName("John").lastName("Doe").userName("johndoe").build())
                .club(clubId == null ? null : ClubEmbed.builder().clubId(clubId).title("Club " + clubId).build())
                .tags(List.of())
                .deleted(false)
                .build());
    }

    private void seedParticipantDocument(Integer debateId, Integer userId, String status) {
        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(
                        ParticipantItem.builder()
                                .participantId(userId * 10)
                                .user(UserEmbed.builder().userId(userId).firstName("John").lastName("Doe").userName("johndoe").build())
                                .side("OBSERVER")
                                .role("PARTICIPANT")
                                .status(status)
                                .build()
                ))
                .build());
    }
}
