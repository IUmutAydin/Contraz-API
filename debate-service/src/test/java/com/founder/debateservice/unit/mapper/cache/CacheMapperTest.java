package com.founder.debateservice.unit.mapper.cache;

import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.dto.response.debate.DebateListResponse;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.mapper.cache.CacheMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class CacheMapperTest {

    private final CacheMapper mapper = Mappers.getMapper(CacheMapper.class);

    @Test
    void toLiveDebateDocument_fromStartedEvent_shouldMapAllFields() {
        var now = Instant.parse("2025-01-01T00:00:00Z");
        var event = new DebateStartedEvent(1, "Test Debate", "ONE_VS_ONE", "PUBLIC", List.of("science", "tech"), 100, now, "LIVE", now, List.of());

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1);
        assertThat(result.getTitle()).isEqualTo("Test Debate");
        assertThat(result.getFormat()).isEqualTo("ONE_VS_ONE");
        assertThat(result.getVisibility()).isEqualTo("PUBLIC");
        assertThat(result.getTags()).containsExactly("science", "tech");
        assertThat(result.getCreatorId()).isEqualTo(100);
        assertThat(result.getCreatedAt()).isEqualTo(now);
        assertThat(result.getStatus()).isEqualTo("LIVE");
    }

    @Test
    void toLiveDebateDocument_fromStartedEvent_shouldKeepOnlyClubCacheSnapshot() {
        var now = Instant.parse("2025-01-01T00:00:00Z");
        var event = new DebateStartedEvent(1, "Test Debate", "ONE_VS_ONE", "CLUB", List.of(), 100,
                now, "LIVE", now, List.of(), 7, "Club", "banner-7", null, null);

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result.getClubId()).isEqualTo(7);
        assertThat(result.getClubTitle()).isEqualTo("Club");
        assertThat(result.getClubBannerRef()).isEqualTo("banner-7");
    }

    @Test
    void toLiveDebateDocument_fromStartedEvent_nullTags_shouldMapEmptyTags() {
        var now = Instant.now();
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC", null, 100, now, "LIVE", now, List.of());

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result.getTags()).isNull();
    }

    @Test
    void toLiveDebateDocument_fromUpdatedEvent_shouldMapAllFields() {
        var now = Instant.parse("2025-06-01T12:00:00Z");
        var event = new DebateUpdatedEvent(2, "Updated Title", "Updated desc", 200, now, "LIVE", "TEAM",
                "INVITE_ONLY", "en", 10, null, 60, "No rules", List.of("ai"), false);

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(2);
        assertThat(result.getTitle()).isEqualTo("Updated Title");
        assertThat(result.getFormat()).isEqualTo("TEAM");
        assertThat(result.getVisibility()).isEqualTo("INVITE_ONLY");
        assertThat(result.getTags()).containsExactly("ai");
        assertThat(result.getCreatorId()).isEqualTo(200);
        assertThat(result.getCreatedAt()).isEqualTo(now);
        assertThat(result.getStatus()).isEqualTo("LIVE");
    }

    @Test
    void toLiveDebateDocument_fromUpdatedEvent_nullTags_shouldMapNullTags() {
        var now = Instant.now();
        var event = new DebateUpdatedEvent(1, "Title", "desc", 100, now, "LIVE", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, null, false);

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result.getTags()).isNull();
    }

    @Test
    void toLiveDebateDocument_fromStartedEvent_shouldMapLimits() {
        var now = Instant.parse("2025-01-01T00:00:00Z");
        var event = new DebateStartedEvent(1, "Test Debate", "ONE_VS_ONE", "PUBLIC", List.of(), 100,
                now, "LIVE", now, List.of(), null, null, null, 200, 20);

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result.getMaxParticipants()).isEqualTo(200);
        assertThat(result.getMaxDebaters()).isEqualTo(20);
    }

    @Test
    void toLiveDebateDocument_fromStartedEvent_withoutLimits_shouldMapNullLimits() {
        var now = Instant.parse("2025-01-01T00:00:00Z");
        var event = new DebateStartedEvent(1, "Test Debate", "ONE_VS_ONE", "PUBLIC", List.of(), 100,
                now, "LIVE", now, List.of());

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result.getMaxParticipants()).isNull();
        assertThat(result.getMaxDebaters()).isNull();
    }

    @Test
    void toLiveDebateDocument_fromUpdatedEvent_shouldMapLimits() {
        var now = Instant.parse("2025-06-01T12:00:00Z");
        var event = new DebateUpdatedEvent(2, "Updated Title", "Updated desc", 200, now, "LIVE", "TEAM",
                "INVITE_ONLY", "en", 50, null, 60, "No rules", List.of("ai"), false,
                null, null, null, 25);

        var result = mapper.toLiveDebateDocument(event);

        assertThat(result.getMaxParticipants()).isEqualTo(50);
        assertThat(result.getMaxDebaters()).isEqualTo(25);
    }

    @Test
    void updateLiveDebateDocument_withPopulatedLimits_shouldOverwriteValues() {
        var doc = LiveDebateDocument.builder()
                .id(1)
                .title("Old Title")
                .maxParticipants(200)
                .maxDebaters(20)
                .build();
        var event = new DebateUpdatedEvent(1, "New Title", "desc", 100, Instant.now(), "LIVE",
                "ONE_VS_ONE", "PUBLIC", "en", 300, null, 60, null, null, false,
                null, null, null, 30);

        mapper.updateLiveDebateDocument(event, doc);

        assertThat(doc.getMaxParticipants()).isEqualTo(300);
        assertThat(doc.getMaxDebaters()).isEqualTo(30);
        assertThat(doc.getTitle()).isEqualTo("New Title");
    }

    @Test
    void updateLiveDebateDocument_withNullLimits_shouldPreserveExistingValues() {
        var doc = LiveDebateDocument.builder()
                .id(1)
                .title("Old Title")
                .maxParticipants(200)
                .maxDebaters(20)
                .build();
        var event = new DebateUpdatedEvent(1, "Old Title", "desc", 100, Instant.now(), "LIVE",
                "ONE_VS_ONE", "PUBLIC", "en", null, null, 60, null, null, false);

        mapper.updateLiveDebateDocument(event, doc);

        assertThat(doc.getMaxParticipants()).isEqualTo(200);
        assertThat(doc.getMaxDebaters()).isEqualTo(20);
        assertThat(doc.getTitle()).isEqualTo("Old Title");
    }

    @Test
    void toLiveParticipantDocument_shouldCreateCompositeId() {
        var result = mapper.toLiveParticipantDocument(1, 100, "FOR", "PARTICIPANT", "ACCEPTED");

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("1:100");
        assertThat(result.getDebateId()).isEqualTo(1);
        assertThat(result.getUserId()).isEqualTo(100);
        assertThat(result.getSide()).isEqualTo("FOR");
        assertThat(result.getRole()).isEqualTo("PARTICIPANT");
        assertThat(result.getStatus()).isEqualTo("ACCEPTED");
    }

    @Test
    void toLiveParticipantDocument_withNullSideAndRole_shouldMapNulls() {
        var result = mapper.toLiveParticipantDocument(1, 100, null, null, "DECLINED");

        assertThat(result.getId()).isEqualTo("1:100");
        assertThat(result.getSide()).isNull();
        assertThat(result.getRole()).isNull();
        assertThat(result.getStatus()).isEqualTo("DECLINED");
    }

    @Test
    void toListResponse_shouldMapAllFields() {
        var now = Instant.parse("2025-03-15T10:30:00Z");
        var doc = LiveDebateDocument.builder()
                .id(5)
                .title("Mapped Debate")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .tags(List.of("tag1", "tag2"))
                .creatorId(42)
                .createdAt(now)
                .build();
        var creator = DebateListResponse.CreatorInfo.builder()
                .userId(42)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .build();

        var result = mapper.toListResponse(doc, creator);

        assertThat(result.debateId()).isEqualTo(5);
        assertThat(result.title()).isEqualTo("Mapped Debate");
        assertThat(result.status()).isEqualTo("LIVE");
        assertThat(result.format()).isEqualTo("ONE_VS_ONE");
        assertThat(result.visibility()).isEqualTo("PUBLIC");
        assertThat(result.tags()).containsExactly("tag1", "tag2");
        assertThat(result.createdAt()).isEqualTo(now);
        assertThat(result.participantCount()).isNull();
        assertThat(result.creator()).isNotNull();
        assertThat(result.creator().userId()).isEqualTo(42);
        assertThat(result.creator().firstName()).isEqualTo("John");
        assertThat(result.creator().lastName()).isEqualTo("Doe");
        assertThat(result.creator().userName()).isEqualTo("johndoe");
    }

    @Test
    void toListResponse_shouldMapLimits() {
        var doc = LiveDebateDocument.builder()
                .id(5)
                .title("Mapped Debate")
                .maxParticipants(150)
                .maxDebaters(20)
                .build();

        var result = mapper.toListResponse(doc, null);

        assertThat(result.maxParticipants()).isEqualTo(150);
        assertThat(result.maxDebaters()).isEqualTo(20);
    }

    @Test
    void toListResponse_shouldMapClubSnapshot() {
        var doc = LiveDebateDocument.builder()
                .id(5)
                .title("Club Debate")
                .clubId(7)
                .clubTitle("Club")
                .clubBannerRef("banner-7")
                .build();

        var result = mapper.toListResponse(doc, null);

        assertThat(result.club()).isNotNull();
        assertThat(result.club().clubId()).isEqualTo(7);
        assertThat(result.club().title()).isEqualTo("Club");
        assertThat(result.club().bannerRef()).isEqualTo("banner-7");
    }

    @Test
    void toListResponse_nullTags_shouldMapNullTags() {
        var doc = LiveDebateDocument.builder().id(1).tags(null).build();

        var result = mapper.toListResponse(doc, null);

        assertThat(result.tags()).isNull();
        assertThat(result.creator()).isNull();
    }

    @Test
    void parseInstant_null_shouldReturnNull() {
        var result = mapper.parseInstant(null);

        assertThat(result).isNull();
    }

    @Test
    void parseInstant_validString_shouldReturnParsed() {
        var instant = Instant.parse("2025-01-01T00:00:00Z");

        var result = mapper.parseInstant("2025-01-01T00:00:00Z");

        assertThat(result).isEqualTo(instant);
    }

    @Test
    void parseInstant_blankString_shouldThrowException() {
        assertThat(org.assertj.core.api.Assertions.assertThatThrownBy(() -> mapper.parseInstant("   "))
                .isInstanceOf(java.time.format.DateTimeParseException.class));
    }
}
