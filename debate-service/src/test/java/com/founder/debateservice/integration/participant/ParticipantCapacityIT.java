package com.founder.debateservice.integration.participant;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers(disabledWithoutDocker = true)
class ParticipantCapacityIT extends BaseIT {

    @Autowired
    private DebateRepository debateRepository;

    @Autowired
    private DebateParticipantRepository participantRepository;

    @Test
    void join_roomFull_nonCreator_returns409DebateCapacityReached() throws Exception {
        var debate = saveDebate("Room Capacity Debate", 1, 3, 20);
        saveParticipant(debate, 1, ParticipantSide.OBSERVER, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 2, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 3, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);

        mockMvc.perform(post("/debates/{id}/join", debate.getId())
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "4")
                        .header("X-User-Email", "user4@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.businessErrorCode").value(404))
                .andExpect(jsonPath("$.code").value("DEBATE_CAPACITY_REACHED"))
                .andExpect(jsonPath("$.message").value("Debate has reached maximum participant capacity"));

        assertThat(participantRepository.countByDebateIdAndStatus(
                debate.getId(), ParticipantStatus.ACCEPTED)).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%ParticipantJoinedEvent'",
                Integer.class, String.valueOf(debate.getId()))).isEqualTo(0);
    }

    @Test
    void join_roomFull_creator_returns200AndReacceptsWhenLeft() throws Exception {
        var debate = saveDebate("Creator Bypass Debate", 1, 3, 20);
        saveParticipant(debate, 2, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 3, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 4, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        var creator = saveParticipant(debate, 1, ParticipantSide.OBSERVER, ParticipantRole.CREATOR, ParticipantStatus.LEFT);

        mockMvc.perform(post("/debates/{id}/join", debate.getId())
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(creator.getId()))
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.side").value("OBSERVER"))
                .andExpect(jsonPath("$.role").value("CREATOR"));

        assertThat(participantRepository.countByDebateIdAndStatus(
                debate.getId(), ParticipantStatus.ACCEPTED)).isEqualTo(4);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%ParticipantJoinedEvent'",
                Integer.class, String.valueOf(debate.getId()))).isEqualTo(1);
    }

    @Test
    void changeSide_debaterCeilingFull_observerToDebater_returns409DebaterCapacityReached() throws Exception {
        var debate = saveDebate("Debater Ceiling Debate", 1, 10, 2);
        saveParticipant(debate, 1, ParticipantSide.OBSERVER, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 2, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 3, ParticipantSide.AGAINST, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 4, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 5, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);

        mockMvc.perform(patch("/debates/{id}/side/{userId}", debate.getId(), 4)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"FOR\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.businessErrorCode").value(407))
                .andExpect(jsonPath("$.code").value("DEBATE_DEBATER_CAPACITY_REACHED"))
                .andExpect(jsonPath("$.message").value("Debate has reached maximum debater capacity"));

        var target = participantRepository.findByDebateIdAndUserId(debate.getId(), 4).orElseThrow();
        assertThat(target.getSide()).isEqualTo(ParticipantSide.OBSERVER);
        assertThat(participantRepository.countAcceptedByDebateIdAndSideNot(
                debate.getId(), ParticipantSide.OBSERVER)).isEqualTo(2);
    }

    @Test
    void changeSide_debaterCeilingFull_debaterToDebater_returns200() throws Exception {
        var debate = saveDebate("Debater Swap Debate", 1, 10, 2);
        saveParticipant(debate, 1, ParticipantSide.OBSERVER, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        var forSided = saveParticipant(debate, 2, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        saveParticipant(debate, 3, ParticipantSide.AGAINST, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);

        mockMvc.perform(patch("/debates/{id}/side/{userId}", debate.getId(), 2)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"side\": \"AGAINST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(forSided.getId()))
                .andExpect(jsonPath("$.side").value("AGAINST"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        var target = participantRepository.findByDebateIdAndUserId(debate.getId(), 2).orElseThrow();
        assertThat(target.getSide()).isEqualTo(ParticipantSide.AGAINST);
    }

    @Test
    void migration_v6DebatesTable_hasCapacityColumnsWithDefaults() {
        var columnCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_name = 'debates' AND column_name IN ('max_participants', 'max_debaters')
                """, Integer.class);
        assertThat(columnCount).isEqualTo(2);

        var maxDebatersNullable = jdbcTemplate.queryForObject("""
                SELECT is_nullable FROM information_schema.columns
                WHERE table_name = 'debates' AND column_name = 'max_debaters'
                """, String.class);
        assertThat(maxDebatersNullable).isEqualTo("NO");

        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (3420, 'Migration Defaults', 1, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', NOW())
                """);

        var limits = jdbcTemplate.queryForMap(
                "SELECT max_participants, max_debaters FROM debates WHERE debate_id = 3420");
        assertThat(limits.get("max_participants")).isEqualTo(200);
        assertThat(limits.get("max_debaters")).isEqualTo(20);
    }

    @Test
    void patch_limitFieldsInPayload_ignoredAndExistingLimitsUnchanged() throws Exception {
        var debate = saveDebate("Immutable Limits Debate", 1, 5, 10);

        mockMvc.perform(patch("/debates/{id}", debate.getId())
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "john@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "settings": {
                                        "title": "Immutable Limits Patched",
                                        "maxParticipants": 999,
                                        "maxDebaters": 2
                                    }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Immutable Limits Patched"))
                .andExpect(jsonPath("$.maxParticipants").value(5))
                .andExpect(jsonPath("$.maxDebaters").value(10));

        var limits = jdbcTemplate.queryForMap(
                "SELECT max_participants, max_debaters FROM debates WHERE debate_id = ?", debate.getId());
        assertThat(limits.get("max_participants")).isEqualTo(5);
        assertThat(limits.get("max_debaters")).isEqualTo(10);
    }

    private Debate saveDebate(String title, Integer creatorId, int maxParticipants, int maxDebaters) {
        return debateRepository.save(Debate.builder()
                .title(title)
                .creatorId(creatorId)
                .maxParticipants(maxParticipants)
                .maxDebaters(maxDebaters)
                .build());
    }

    private DebateParticipant saveParticipant(Debate debate, Integer userId, ParticipantSide side,
                                              ParticipantRole role, ParticipantStatus status) {
        return participantRepository.save(DebateParticipant.builder()
                .debate(debate)
                .userId(userId)
                .side(side)
                .role(role)
                .status(status)
                .build());
    }
}
