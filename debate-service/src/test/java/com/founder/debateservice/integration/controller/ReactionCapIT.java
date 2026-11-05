package com.founder.debateservice.integration.controller;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.debate.DebateArgumentDocument;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.dto.request.debate.ReactionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "reactions.max-count-cells=2")
class ReactionCapIT extends BaseIT {

    private static final String FIRE = "\uD83D\uDD25";
    private static final String HEART = "\u2764";
    private static final String UNICORN = "\uD83E\uDD84";

    private static final int CREATOR_ID = 99;
    private static final int USER_ONE = 10;
    private static final int USER_TWO = 20;
    private static final int USER_THREE = 30;

    private String stateKey(int debateId) {
        return "debate:reaction:state:" + debateId;
    }

    private String countsKey(int debateId) {
        return "debate:reactions:" + debateId;
    }

    private void seedDebate(int debateId) {
        jdbcTemplate.execute("INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at) OVERRIDING SYSTEM VALUE VALUES (" + debateId + ", 'Test', " + CREATOR_ID + ", 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NOW())");
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId).title("Test").status("LIVE").format("ONE_VS_ONE").visibility("PUBLIC")
                .creator(UserEmbed.builder().userId(CREATOR_ID).firstName("John").lastName("Doe").build())
                .tags(List.of()).build());

        int participantId = 1;
        for (int userId : List.of(USER_ONE, USER_TWO, USER_THREE)) {
            jdbcTemplate.execute("INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES (" + participantId + ", " + debateId + ", " + userId + ", 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())");
            mongoTemplate.save(UserProfileDocument.builder()
                    .userId(userId).firstName("Test").lastName("User").userName("testuser")
                    .email("test@test.com").enabled(true).build());
            participantId++;
        }

        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(
                        ParticipantItem.builder().participantId(1)
                                .user(UserEmbed.builder().userId(USER_ONE).firstName("Test").build())
                                .side("FOR").role("PARTICIPANT").status("ACCEPTED").build(),
                        ParticipantItem.builder().participantId(2)
                                .user(UserEmbed.builder().userId(USER_TWO).firstName("Test").build())
                                .side("FOR").role("PARTICIPANT").status("ACCEPTED").build(),
                        ParticipantItem.builder().participantId(3)
                                .user(UserEmbed.builder().userId(USER_THREE).firstName("Test").build())
                                .side("FOR").role("PARTICIPANT").status("ACCEPTED").build()))
                .build());
    }

    private String seedArgument(int debateId, String content) {
        String argId = UUID.randomUUID().toString();
        mongoTemplate.save(DebateArgumentDocument.builder()
                .argumentId(argId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participantId(1)
                .user(UserEmbed.builder().userId(CREATOR_ID).firstName("Test").lastName("User").userName("testuser").build())
                .side("FOR")
                .content(content)
                .createdAt(Instant.now())
                .deleted(false)
                .build());
        return argId;
    }

    private void react(int debateId, String argId, int userId, String emoji) throws Exception {
        mockMvc.perform(post("/debates/{id}/argument/{argId}/react", debateId, argId)
                        .header("X-Gateway-Secret", GATEWAY_SECRET)
                        .header("X-User-Id", String.valueOf(userId))
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReactionRequest(emoji))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value(emoji))
                .andExpect(jsonPath("$.user.userId").value(userId));
    }

    private void fillCap(int debateId, String argId) throws Exception {
        react(debateId, argId, USER_ONE, FIRE);
        react(debateId, argId, USER_TWO, HEART);

        assertThat(redisTemplate.opsForHash().size(countsKey(debateId))).isEqualTo(2L);
    }

    @Test
    void addReaction_existingCellWhenCapReached_shouldStillPersist() throws Exception {
        int debateId = 301;
        seedDebate(debateId);
        String argId = seedArgument(debateId, "Argument with an already used cell");

        fillCap(debateId, argId);
        react(debateId, argId, USER_THREE, FIRE);

        assertThat(redisTemplate.opsForHash().hasKey(stateKey(debateId), argId + ":" + USER_THREE)).isTrue();
        assertThat(redisTemplate.opsForHash().get(countsKey(debateId), argId + ":" + FIRE)).isEqualTo("2");
        assertThat(redisTemplate.opsForHash().size(countsKey(debateId))).isEqualTo(2L);
    }

    @Test
    void addReaction_newCellWhenCapReached_shouldBeSilentNoOp() throws Exception {
        int debateId = 302;
        seedDebate(debateId);
        String argId = seedArgument(debateId, "Argument that cannot open a new cell");

        fillCap(debateId, argId);
        react(debateId, argId, USER_THREE, UNICORN);

        assertThat(redisTemplate.opsForHash().hasKey(stateKey(debateId), argId + ":" + USER_THREE)).isFalse();
        assertThat(redisTemplate.opsForHash().hasKey(countsKey(debateId), argId + ":" + UNICORN)).isFalse();
        assertThat(redisTemplate.opsForHash().size(countsKey(debateId))).isEqualTo(2L);
    }

    @Test
    void addReaction_newArgumentWhenCapReached_shouldBeSilentNoOp() throws Exception {
        int debateId = 303;
        seedDebate(debateId);
        String firstArg = seedArgument(debateId, "Argument that fills the cap");
        String secondArg = seedArgument(debateId, "Argument that cannot open a new cell");

        fillCap(debateId, firstArg);
        react(debateId, secondArg, USER_THREE, FIRE);

        assertThat(redisTemplate.opsForHash().hasKey(stateKey(debateId), secondArg + ":" + USER_THREE)).isFalse();
        assertThat(redisTemplate.opsForHash().hasKey(countsKey(debateId), secondArg + ":" + FIRE)).isFalse();
    }
}
