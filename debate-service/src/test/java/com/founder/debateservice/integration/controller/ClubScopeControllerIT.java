package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ClubEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ClubScopeControllerIT extends BaseIT {

    @Test
    void create_clubDebateWithAcceptedMembership_persistsClubAndSnapshot() throws Exception {
        seedClub(7, 1, "Technology Club");
        seedMembership(8, 7, 1, "CREATOR", "ACCEPTED");

        var result = mockMvc.perform(post("/debates")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("CLUB", 7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("CLUB"))
                .andExpect(jsonPath("$.club.clubId").value(7))
                .andExpect(jsonPath("$.club.title").value("Technology Club"))
                .andReturn();

        var debateId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        var persistedClubId = jdbcTemplate.queryForObject(
                "SELECT club_id FROM debates WHERE debate_id = ?", Integer.class, debateId);

        assertThat(persistedClubId).isEqualTo(7);
    }

    @Test
    void create_clubDebateWithoutAcceptedMembership_returnsForbidden() throws Exception {
        seedClub(7, 1, "Technology Club");

        mockMvc.perform(post("/debates")
                        .headers(authHeaders(2))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("CLUB", 7)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(421));
    }

    @Test
    void create_publicDebateWithClub_isAllowed() throws Exception {
        seedClub(7, 1, "Technology Club");
        seedMembership(8, 7, 1, "CREATOR", "ACCEPTED");

        mockMvc.perform(post("/debates")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson("PUBLIC", 7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("PUBLIC"))
                .andExpect(jsonPath("$.club.clubId").value(7));
    }

    @Test
    void update_clubIdChange_returnsBadRequestAndKeepsOriginalClub() throws Exception {
        seedClub(7, 1, "Original Club");
        seedDebate(20, 1, "CLUB", 7);
        seedMongoSession(20, "Original Debate", "DRAFT", "CLUB", 7);

        mockMvc.perform(put("/debates/20")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson("Updated Debate", "PUBLIC", 8)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(423));

        var persistedClubId = jdbcTemplate.queryForObject(
                "SELECT club_id FROM debates WHERE debate_id = 20", Integer.class);
        assertThat(persistedClubId).isEqualTo(7);
    }

    @Test
    void patch_clubIdChange_returnsBadRequestAndKeepsOriginalClub() throws Exception {
        seedClub(7, 1, "Original Club");
        seedDebate(21, 1, "CLUB", 7);
        seedMongoSession(21, "Original Debate", "DRAFT", "CLUB", 7);

        mockMvc.perform(patch("/debates/21")
                        .headers(authHeaders(1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settings\":{\"clubId\":8}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(423));

        var persistedClubId = jdbcTemplate.queryForObject(
                "SELECT club_id FROM debates WHERE debate_id = 21", Integer.class);
        assertThat(persistedClubId).isEqualTo(7);
    }

    @Test
    void list_clubDebate_isVisibleWithoutClubMembership() throws Exception {
        seedMongoSession(30, "Public Club Debate", "DRAFT", "CLUB", 7);

        mockMvc.perform(get("/debates")
                        .headers(authHeaders(99)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].club.clubId").value(7))
                .andExpect(jsonPath("$.content[0].club.title").value("Technology Club"))
                .andExpect(jsonPath("$.content[0].visibility").value("CLUB"));
    }

    @Test
    void detail_clubDebate_requiresClubMemberOrDebateParticipant() throws Exception {
        seedClub(7, 1, "Technology Club");
        seedMembership(10, 7, 2, "MEMBER", "ACCEPTED");
        seedMongoSession(31, "Readable Club Debate", "DRAFT", "CLUB", 7);

        mockMvc.perform(get("/debates/31")
                        .headers(authHeaders(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.club.clubId").value(7))
                .andExpect(jsonPath("$.club.title").value("Technology Club"));

        mockMvc.perform(get("/debates/31")
                        .headers(authHeaders(99)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(402));
    }

    @Test
    void join_clubDebateByKickedClubMember_createsJoinRequest() throws Exception {
        seedClub(7, 1, "Technology Club");
        seedMembership(9, 7, 2, "MEMBER", "KICKED");
        seedDebate(40, 1, "CLUB", 7);
        seedMongoSession(40, "Club Debate", "DRAFT", "CLUB", 1);

        mockMvc.perform(post("/debates/40/join")
                        .headers(authHeaders(2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("JOIN_REQUESTED"));
    }

    private org.springframework.http.HttpHeaders authHeaders(Integer userId) {
        var headers = new org.springframework.http.HttpHeaders();
        headers.add("X-Gateway-Secret", GATEWAY_SECRET);
        headers.add("X-User-Id", userId.toString());
        headers.add("X-User-Email", "user" + userId + "@test.com");
        headers.add("X-User-Roles", "USER");
        return headers;
    }

    private String createJson(String visibility, Integer clubId) {
        return """
                {
                    "settings": {
                        "title": "Club Debate",
                        "description": "desc",
                        "format": "ONE_VS_ONE",
                        "visibility": "%s",
                        "language": "tr",
                        "maxParticipants": 2,
                        "scheduledAt": null,
                        "durationMinutes": 60,
                        "rules": null,
                        "tags": [],
                        "clubId": %d
                    }
                }
                """.formatted(visibility, clubId);
    }

    private String updateJson(String title, String visibility, Integer clubId) {
        return """
                {
                    "settings": {
                        "title": "%s",
                        "description": "updated desc",
                        "format": "ONE_VS_ONE",
                        "visibility": "%s",
                        "language": "tr",
                        "maxParticipants": 2,
                        "scheduledAt": null,
                        "durationMinutes": 60,
                        "rules": null,
                        "tags": [],
                        "clubId": %d
                    }
                }
                """.formatted(title, visibility, clubId);
    }

    private void seedClub(Integer clubId, Integer creatorId, String title) {
        jdbcTemplate.update("""
                INSERT INTO clubs (club_id, title, visibility, creator_user_id, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (?, ?, ?::club_visibility, ?, NOW())
                """, clubId, title, "PUBLIC", creatorId);
    }

    private void seedMembership(Integer membershipId, Integer clubId, Integer userId,
                                String role, String status) {
        jdbcTemplate.update("""
                INSERT INTO club_memberships (membership_id, club_id, user_id, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (?, ?, ?, ?::club_membership_role, ?::club_membership_status, NOW())
                """, membershipId, clubId, userId, role, status);
    }

    private void seedDebate(Integer debateId, Integer creatorId, String visibility, Integer clubId) {
        jdbcTemplate.update("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility,
                                     language, max_participants, club_id, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (?, 'Seeded Debate', ?, 'DRAFT', 'ONE_VS_ONE', ?::debate_visibility,
                        'tr', 2, ?, NOW())
                """, debateId, creatorId, visibility, clubId);
    }

    private void seedMongoSession(Integer debateId, String title, String status, String visibility,
                                  Integer clubId) {
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title(title)
                .status(status)
                .format("ONE_VS_ONE")
                .visibility(visibility)
                .language("tr")
                .maxParticipants(2)
                .creator(UserEmbed.builder()
                        .userId(1)
                        .firstName("John")
                        .lastName("Doe")
                        .userName("johndoe")
                        .build())
                .club(ClubEmbed.builder()
                        .clubId(clubId)
                        .title("Technology Club")
                        .bannerRef("banner-7")
                        .build())
                .tags(List.of())
                .deleted(false)
                .build());
    }
}
