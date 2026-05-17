package com.founder.debateapp.integration.kafka;

import com.founder.debateapp.config.KafkaBaseIT;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.kafka.inbound.ProfileUpdatedEvent;
import com.founder.debateapp.kafka.inbound.UserCreatedEvent;
import com.founder.debateapp.kafka.inbound.UserDeletedEvent;
import com.founder.debateapp.kafka.inbound.UserSoftDeletedEvent;
import com.founder.debateapp.kafka.inbound.UserUpdatedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class UserEventConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "user.events";

    @Test
    void userCreated_shouldCreateProfile() {
        var event = new UserCreatedEvent(1, "john@test.com", "John", "Doe", "johndoe", true);
        kafkaTemplate.send(TOPIC, "1", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("userId").is(1)), UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getFirstName()).isEqualTo("John");
            assertThat(doc.getLastName()).isEqualTo("Doe");
            assertThat(doc.getUserName()).isEqualTo("johndoe");
            assertThat(doc.getEmail()).isEqualTo("john@test.com");
            assertThat(doc.getEnabled()).isTrue();
            assertThat(doc.getDeleted()).isFalse();
        });
    }

    @Test
    void userUpdated_shouldUpdateProfile() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(2).firstName("Old").lastName("Name").userName("oldname")
                .email("old@test.com").enabled(true).deleted(false).build());

        var event = new UserUpdatedEvent(2, "new@test.com", "New", "Name", "newname", true);
        kafkaTemplate.send(TOPIC, "2", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("userId").is(2)), UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getFirstName()).isEqualTo("New");
            assertThat(doc.getLastName()).isEqualTo("Name");
            assertThat(doc.getUserName()).isEqualTo("newname");
            assertThat(doc.getEmail()).isEqualTo("new@test.com");
        });
    }

    @Test
    void userUpdated_shouldPropagateToEmbeds() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(3).firstName("Old").lastName("Name").userName("oldname")
                .email("old@test.com").enabled(true).deleted(false).build());

        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(10).title("Test").status("DRAFT").format("ONE_VS_ONE")
                .visibility("PUBLIC").language("en").maxParticipants(2)
                .creator(UserEmbed.builder().userId(3).firstName("Old").lastName("Name").userName("oldname").build())
                .tags(List.of()).deleted(false).build());

        var event = new UserUpdatedEvent(3, "new@test.com", "Updated", "Name", "updatedname", true);
        kafkaTemplate.send(TOPIC, "3", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var session = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(10)), DebateSessionDocument.class);
            assertThat(session).isNotNull();
            assertThat(session.getCreator().getFirstName()).isEqualTo("Updated");
            assertThat(session.getCreator().getLastName()).isEqualTo("Name");
            assertThat(session.getCreator().getUserName()).isEqualTo("updatedname");
        });
    }

    @Test
    void profileUpdated_shouldUpdateProfileFields() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(4).firstName("John").lastName("Doe").userName("johndoe")
                .email("john@test.com").enabled(true).deleted(false)
                .bio("old bio").education("old edu").location("old location").build());

        var event = new ProfileUpdatedEvent(4, "new bio", "PhD", "pic-123", "Istanbul");
        kafkaTemplate.send(TOPIC, "4", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("userId").is(4)), UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getBio()).isEqualTo("new bio");
            assertThat(doc.getEducation()).isEqualTo("PhD");
            assertThat(doc.getProfilePictureId()).isEqualTo("pic-123");
            assertThat(doc.getLocation()).isEqualTo("Istanbul");
        });
    }

    @Test
    void profileUpdated_shouldPropagateProfilePictureToEmbeds() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(5).firstName("Jane").lastName("Smith").userName("janesmith")
                .email("jane@test.com").enabled(true).deleted(false).build());

        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(20).title("Test").status("LIVE").format("ONE_VS_ONE")
                .visibility("PUBLIC").language("en").maxParticipants(2)
                .creator(UserEmbed.builder().userId(5).firstName("Jane").lastName("Smith")
                        .userName("janesmith").profilePictureId(null).build())
                .tags(List.of()).deleted(false).build());

        var event = new ProfileUpdatedEvent(5, null, null, "pic-999", null);
        kafkaTemplate.send(TOPIC, "5", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var session = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(20)), DebateSessionDocument.class);
            assertThat(session).isNotNull();
            assertThat(session.getCreator().getProfilePictureId()).isEqualTo("pic-999");
        });
    }

    @Test
    void userSoftDeleted_shouldAnonymize() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(6).firstName("John").lastName("Doe").userName("johndoe")
                .email("john@test.com").enabled(true).deleted(false).build());

        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(30).title("Test").status("LIVE").format("ONE_VS_ONE")
                .visibility("PUBLIC").language("en").maxParticipants(2)
                .creator(UserEmbed.builder().userId(6).firstName("John").lastName("Doe")
                        .userName("johndoe").profilePictureId("pic-1").build())
                .tags(List.of()).deleted(false).build());

        mongoTemplate.save(DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(30).build())
                .participants(List.of(ParticipantItem.builder()
                        .participantId(1)
                        .user(UserEmbed.builder().userId(6).firstName("John").lastName("Doe")
                                .userName("johndoe").profilePictureId("pic-1").build())
                        .side("FOR").role("PARTICIPANT").status("ACCEPTED").build()))
                .build());

        var event = new UserSoftDeletedEvent(6);
        kafkaTemplate.send(TOPIC, "6", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var profile = mongoTemplate.findOne(
                    new Query(Criteria.where("userId").is(6)), UserProfileDocument.class);
            assertThat(profile).isNotNull();
            assertThat(profile.getFirstName()).isEqualTo("[Deleted User]");
            assertThat(profile.getEmail()).isNull();
            assertThat(profile.getEnabled()).isFalse();
            assertThat(profile.getDeleted()).isTrue();

            var session = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(30)), DebateSessionDocument.class);
            assertThat(session).isNotNull();
            assertThat(session.getCreator().getFirstName()).isEqualTo("[Deleted User]");
            assertThat(session.getCreator().getProfilePictureId()).isNull();

            var participantDoc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(30)), DebateParticipantDocument.class);
            assertThat(participantDoc).isNotNull();
            assertThat(participantDoc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getUser().getFirstName()).isEqualTo("[Deleted User]");
                assertThat(p.getUser().getProfilePictureId()).isNull();
            });
        });
    }

    @Test
    void userDeleted_shouldDeleteProfileAndInvalidateRedis() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(7).firstName("John").lastName("Doe").userName("johndoe")
                .email("john@test.com").enabled(true).deleted(false).build());

        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(40).title("Test").status("DRAFT").format("ONE_VS_ONE")
                .visibility("PUBLIC").language("en").maxParticipants(2)
                .creator(UserEmbed.builder().userId(7).firstName("John").lastName("Doe")
                        .userName("johndoe").profilePictureId("pic-1").build())
                .tags(List.of()).deleted(false).build());

        redisTemplate.opsForHash().put("user:profile:7", "firstName", "John");
        redisTemplate.opsForHash().put("user:profile:7", "lastName", "Doe");

        var event = new UserDeletedEvent(7);
        kafkaTemplate.send(TOPIC, "7", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var profile = mongoTemplate.findOne(
                    new Query(Criteria.where("userId").is(7)), UserProfileDocument.class);
            assertThat(profile).isNull();

            var session = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(40)), DebateSessionDocument.class);
            assertThat(session).isNotNull();
            assertThat(session.getCreator().getFirstName()).isEqualTo("[Deleted User]");
            assertThat(session.getCreator().getProfilePictureId()).isNull();

            assertThat(redisTemplate.hasKey("user:profile:7")).isFalse();
        });
    }
}
