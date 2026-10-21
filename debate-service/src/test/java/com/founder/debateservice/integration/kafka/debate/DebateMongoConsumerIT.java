package com.founder.debateservice.integration.kafka.debate;

import com.founder.debateservice.config.KafkaBaseIT;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantDeclinedEvent;
import com.founder.debateservice.event.participant.ParticipantInvitedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class DebateMongoConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "debate.events";

    private DebateSessionDocument seedSession(Integer debateId, String status) {
        var doc = DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Test Debate")
                .description("desc")
                .status(status)
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .language("en")
                .maxParticipants(2)
                .durationMinutes(60)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build();
        return mongoTemplate.save(doc);
    }

    private void seedParticipantDocument(Integer debateId) {
        var doc = DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of())
                .build();
        mongoTemplate.save(doc);
    }

    @Test
    void debateCreated_shouldCreateSessionDocument() {
        var event = new DebateCreatedEvent(100, "Test Title", "desc", 1, null,
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        kafkaTemplate.send(TOPIC, "100", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(100)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getTitle()).isEqualTo("Test Title");
            assertThat(doc.getStatus()).isEqualTo("DRAFT");
            assertThat(doc.getCreator().getUserId()).isEqualTo(1);
        });
    }

    @Test
    void debateUpdated_shouldUpdateSessionFields() {
        seedSession(200, "DRAFT");

        var event = new DebateUpdatedEvent(200, "Updated Title", "new desc", 1, Instant.now(), "DRAFT", "TEAM",
                "PUBLIC", "tr", 8, null, 30, null, List.of("tech"), false);
        kafkaTemplate.send(TOPIC, "200", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(200)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getTitle()).isEqualTo("Updated Title");
            assertThat(doc.getDescription()).isEqualTo("new desc");
            assertThat(doc.getFormat()).isEqualTo("TEAM");
            assertThat(doc.getTags()).containsExactly("tech");
        });
    }

    @Test
    void debateStarted_shouldUpdateStatusAndStartedAt() {
        seedSession(300, "DRAFT");

        var startedAt = Instant.now();
        var event = new DebateStartedEvent(300, "Test Debate", "ONE_VS_ONE", "PUBLIC", List.of(), 1, Instant.now(), "LIVE", startedAt, List.of());
        kafkaTemplate.send(TOPIC, "300", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(300)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("LIVE");
            assertThat(doc.getStartedAt()).isNotNull();
        });
    }

    @Test
    void debateCompleted_shouldUpdateStatusAndEndedAt() {
        seedSession(400, "LIVE");

        var endedAt = Instant.now();
        var event = new DebateCompletedEvent(400, "COMPLETED", endedAt, "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));
        kafkaTemplate.send(TOPIC, "400", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(400)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("COMPLETED");
            assertThat(doc.getEndedAt()).isNotNull();
        });
    }

    @Test
    void debateCancelled_shouldUpdateStatus() {
        seedSession(500, "LIVE");

        var event = new DebateCancelledEvent(500, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));
        kafkaTemplate.send(TOPIC, "500", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(500)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("CANCELLED");
        });
    }

    @Test
    void debateDeleted_shouldSetDeletedTrue() {
        seedSession(600, "DRAFT");

        var event = new DebateDeletedEvent(600);
        kafkaTemplate.send(TOPIC, "600", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(600)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.isDeleted()).isTrue();
        });
    }

    @Test
    void participantJoined_shouldAddParticipantToDocument() {
        seedSession(700, "DRAFT");
        seedParticipantDocument(700);

        var event = new ParticipantJoinedEvent(10, 700, 50, "Jane", "Doe", "janedoe",
                "picture-50", "FOR", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "700", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(700)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getUser().getUserId()).isEqualTo(50);
                assertThat(p.getUser().getFirstName()).isEqualTo("Jane");
                assertThat(p.getUser().getLastName()).isEqualTo("Doe");
                assertThat(p.getUser().getUserName()).isEqualTo("janedoe");
                assertThat(p.getUser().getProfilePictureId()).isEqualTo("picture-50");
                assertThat(p.getSide()).isEqualTo("FOR");
                assertThat(p.getStatus()).isEqualTo("ACCEPTED");
            });
        });
    }

    @Test
    void participantAccepted_shouldUpdateParticipantStatus() {
        seedSession(800, "LIVE");
        seedParticipantDocument(800);

        var joinEvent = new ParticipantJoinedEvent(20, 800, 60, "Bob", "Smith", "bobsmith",
                "picture-60", "AGAINST", "PARTICIPANT", "JOIN_REQUESTED");
        kafkaTemplate.send(TOPIC, "800", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(800)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getStatus()).isEqualTo("JOIN_REQUESTED"));
        });

        var acceptEvent = new ParticipantAcceptedEvent(20, 800, 60, "Bob", "Smith", "bobsmith",
                "picture-60", "AGAINST", "PARTICIPANT", "ACCEPTED", "Test Debate");
        kafkaTemplate.send(TOPIC, "800", acceptEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(800)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(20);
                assertThat(p.getStatus()).isEqualTo("ACCEPTED");
            });
        });
    }

    @Test
    void participantReinvited_shouldReplaceExistingParticipantStateWithoutDuplicate() {
        seedSession(850, "DRAFT");
        seedParticipantDocument(850);

        var previousEvent = new ParticipantJoinedEvent(25, 850, 65, "Reinvite", "User", "reinviteuser",
                "picture-65", "AGAINST", "MODERATOR", "DECLINED");
        kafkaTemplate.send(TOPIC, "850", previousEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(850)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).hasSize(1);
            assertThat(doc.getParticipants().getFirst().getStatus()).isEqualTo("DECLINED");
        });

        var reinviteEvent = new ParticipantInvitedEvent(25, 850, 65, "Reinvite", "User", "reinviteuser",
                "picture-65", "OBSERVER", "PARTICIPANT", "INVITED", "Test Debate");
        kafkaTemplate.send(TOPIC, "850", reinviteEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(850)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).hasSize(1);
            assertThat(doc.getParticipants().getFirst().getParticipantId()).isEqualTo(25);
            assertThat(doc.getParticipants().getFirst().getSide()).isEqualTo("OBSERVER");
            assertThat(doc.getParticipants().getFirst().getRole()).isEqualTo("PARTICIPANT");
            assertThat(doc.getParticipants().getFirst().getStatus()).isEqualTo("INVITED");
        });
    }

    @Test
    void participantModeratorAssigned_shouldUpdateParticipantRole() {
        seedSession(900, "LIVE");
        seedParticipantDocument(900);

        var joinEvent = new ParticipantJoinedEvent(30, 900, 70, "Mod", "User", "moduser",
                "picture-70", "OBSERVER", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "900", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(900)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).isNotEmpty();
        });

        var modEvent = new ParticipantModeratorAssignedEvent(30, 900, 70, "Mod", "User", "moduser", "picture-70",
                "OBSERVER", "MODERATOR", "ACCEPTED", "Test Debate");
        kafkaTemplate.send(TOPIC, "900", modEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(900)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getRole()).isEqualTo("MODERATOR"));
        });
    }

    @Test
    void participantSideChanged_shouldUpdateByParticipantId() {
        seedSession(1000, "LIVE");
        seedParticipantDocument(1000);

        var joinEvent = new ParticipantJoinedEvent(40, 1000, 110, "Side", "Changer", "sidechanger",
                "picture-110", "FOR", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "1000", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1000)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getSide()).isEqualTo("FOR"));
        });

        var sideEvent = new ParticipantSideChangedEvent(40, 1000, 110, "Jane", "Doe", "janedoe", "picture-110",
                "FOR", "AGAINST", "PARTICIPANT", "ACCEPTED", "Test Debate");
        kafkaTemplate.send(TOPIC, "1000", sideEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1000)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(40);
                assertThat(p.getSide()).isEqualTo("AGAINST");
            });
        });
    }

    @Test
    void participantDeclined_shouldUpdateByParticipantId() {
        seedSession(1100, "LIVE");
        seedParticipantDocument(1100);

        var joinEvent = new ParticipantJoinedEvent(50, 1100, 120, "Decline", "User", "declineuser",
                "picture-120", "OBSERVER", "PARTICIPANT", "INVITED");
        kafkaTemplate.send(TOPIC, "1100", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1100)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getStatus()).isEqualTo("INVITED"));
        });

        var declineEvent = new ParticipantDeclinedEvent(50, 1100, 120, "OBSERVER", "PARTICIPANT", "DECLINED",
                "Decline", "User", "declineuser", "picture-120", List.of(1), "Test Debate");
        kafkaTemplate.send(TOPIC, "1100", declineEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1100)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(50);
                assertThat(p.getStatus()).isEqualTo("DECLINED");
            });
        });
    }

    @Test
    void participantLeft_shouldUpdateByParticipantId() {
        seedSession(1200, "LIVE");
        seedParticipantDocument(1200);

        var joinEvent = new ParticipantJoinedEvent(60, 1200, 130, "Leave", "User", "leaveuser",
                "picture-130", "FOR", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "1200", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1200)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getStatus()).isEqualTo("ACCEPTED"));
        });

        var leftEvent = new ParticipantLeftEvent(60, 1200, 130, "Jane", "Doe", "janedoe", "picture-130",
                "OBSERVER", "PARTICIPANT", "LEFT");
        kafkaTemplate.send(TOPIC, "1200", leftEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1200)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(60);
                assertThat(p.getStatus()).isEqualTo("LEFT");
                assertThat(p.getRole()).isEqualTo("PARTICIPANT");
            });
        });
    }

    @Test
    void participantLeft_creatorShouldPreserveCreatorRole() {
        var debateId = 1250;
        var document = DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of(ParticipantItem.builder()
                        .participantId(61)
                        .user(UserEmbed.builder().userId(1).build())
                        .role("CREATOR")
                        .status("ACCEPTED")
                        .build()))
                .build();
        mongoTemplate.save(document);

        kafkaTemplate.send(TOPIC, String.valueOf(debateId), new ParticipantLeftEvent(
                61, debateId, 1, "Jane", "Doe", "janedoe", "picture-1",
                "OBSERVER", "CREATOR", "LEFT"));

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(debateId)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(61);
                assertThat(p.getStatus()).isEqualTo("LEFT");
                assertThat(p.getRole()).isEqualTo("CREATOR");
            });
        });
    }

    @Test
    void participantKicked_shouldUpdateByParticipantId() {
        seedSession(1300, "LIVE");
        seedParticipantDocument(1300);

        var joinEvent = new ParticipantJoinedEvent(70, 1300, 140, "Kick", "User", "kickuser",
                "picture-140", "AGAINST", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "1300", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1300)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getStatus()).isEqualTo("ACCEPTED"));
        });

        var kickEvent = new ParticipantKickedEvent(70, 1300, 140, "Kick", "User", "kickuser",
                "picture-140", "AGAINST", "PARTICIPANT", "KICKED", "Test Debate");
        kafkaTemplate.send(TOPIC, "1300", kickEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1300)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(70);
                assertThat(p.getStatus()).isEqualTo("KICKED");
            });
        });
    }

    @Test
    void participantModeratorRemoved_shouldUpdateByParticipantId() {
        seedSession(1400, "LIVE");
        seedParticipantDocument(1400);

        var joinEvent = new ParticipantJoinedEvent(80, 1400, 150, "Mod", "Removed", "modremoved",
                "picture-150", "OBSERVER", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "1400", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1400)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).isNotEmpty();
        });

        var assignEvent = new ParticipantModeratorAssignedEvent(80, 1400, 150, "Mod", "Removed", "modremoved", "picture-150",
                "OBSERVER", "MODERATOR", "ACCEPTED", "Test Debate");
        kafkaTemplate.send(TOPIC, "1400", assignEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1400)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getRole()).isEqualTo("MODERATOR"));
        });

        var removeEvent = new ParticipantModeratorRemovedEvent(80, 1400, 150, "Mod", "Removed", "modremoved", "picture-150",
                "OBSERVER", "PARTICIPANT", "ACCEPTED", "Test Debate");
        kafkaTemplate.send(TOPIC, "1400", removeEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(1400)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(80);
                assertThat(p.getRole()).isEqualTo("PARTICIPANT");
            });
        });
    }
}
