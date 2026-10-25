package com.founder.debateservice.integration.kafka.club;

import com.founder.debateservice.config.KafkaBaseIT;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ClubEmbed;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.kafka.inbound.club.ClubUpdatedEvent;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class ClubSnapshotConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "club.events";
    private static final Integer CLUB_ID = 907;
    private static final Integer FIRST_DEBATE_ID = 90701;
    private static final Integer SECOND_DEBATE_ID = 90702;
    private static final Integer OTHER_CLUB_DEBATE_ID = 90703;

    @Autowired
    private LiveDebateRedisRepository liveDebateRedisRepository;

    private void saveSession(Integer debateId, Integer clubId, String title, String bannerRef) {
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Debate " + debateId)
                .club(ClubEmbed.builder()
                        .clubId(clubId)
                        .title(title)
                        .bannerRef(bannerRef)
                        .build())
                .build());
    }

    private void saveLiveDebate(Integer debateId, Integer clubId, String title, String bannerRef) {
        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(debateId)
                .title("Debate " + debateId)
                .status("LIVE")
                .clubId(clubId)
                .clubTitle(title)
                .clubBannerRef(bannerRef)
                .build());
    }

    @Test
    void clubUpdated_shouldRefreshMongoAndLiveCacheSnapshots() {
        saveSession(FIRST_DEBATE_ID, CLUB_ID, "Old Club", null);
        saveSession(SECOND_DEBATE_ID, CLUB_ID, "Old Club", "old-banner");
        saveSession(OTHER_CLUB_DEBATE_ID, CLUB_ID + 1, "Other Club", "other-banner");
        saveLiveDebate(FIRST_DEBATE_ID, CLUB_ID, "Old Club", null);
        saveLiveDebate(SECOND_DEBATE_ID, CLUB_ID, "Old Club", "old-banner");
        saveLiveDebate(OTHER_CLUB_DEBATE_ID, CLUB_ID + 1, "Other Club", "other-banner");

        var event = new ClubUpdatedEvent(CLUB_ID, "Updated Club", "Description", "Rules",
                "new-banner", "PUBLIC", 42, false);
        kafkaTemplate.send(TOPIC, String.valueOf(CLUB_ID), event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            assertMongoSnapshot(FIRST_DEBATE_ID, "Updated Club", "new-banner");
            assertMongoSnapshot(SECOND_DEBATE_ID, "Updated Club", "new-banner");
            assertMongoSnapshot(OTHER_CLUB_DEBATE_ID, "Other Club", "other-banner");

            assertLiveSnapshot(FIRST_DEBATE_ID, "Updated Club", "new-banner");
            assertLiveSnapshot(SECOND_DEBATE_ID, "Updated Club", "new-banner");
            assertLiveSnapshot(OTHER_CLUB_DEBATE_ID, "Other Club", "other-banner");
        });

        var bannerRemovedEvent = new ClubUpdatedEvent(CLUB_ID, "Updated Club", "Description", "Rules",
                null, "PUBLIC", 42, false);
        kafkaTemplate.send(TOPIC, String.valueOf(CLUB_ID), bannerRemovedEvent);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            assertMongoSnapshot(FIRST_DEBATE_ID, "Updated Club", null);
            assertMongoSnapshot(SECOND_DEBATE_ID, "Updated Club", null);
            assertLiveSnapshot(FIRST_DEBATE_ID, "Updated Club", null);
            assertLiveSnapshot(SECOND_DEBATE_ID, "Updated Club", null);
        });
    }

    private void assertMongoSnapshot(Integer debateId, String title, String bannerRef) {
        var session = mongoTemplate.findOne(
                new Query(Criteria.where("debateId").is(debateId)), DebateSessionDocument.class);
        assertThat(session).isNotNull();
        assertThat(session.getClub().getTitle()).isEqualTo(title);
        assertThat(session.getClub().getBannerRef()).isEqualTo(bannerRef);
    }

    private void assertLiveSnapshot(Integer debateId, String title, String bannerRef) {
        var liveDebate = liveDebateRedisRepository.findById(debateId);
        assertThat(liveDebate).isPresent();
        assertThat(liveDebate.get().getClubTitle()).isEqualTo(title);
        assertThat(liveDebate.get().getClubBannerRef()).isEqualTo(bannerRef);
    }
}
