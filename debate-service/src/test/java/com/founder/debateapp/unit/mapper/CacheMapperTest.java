package com.founder.debateapp.unit.mapper;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import com.founder.debateapp.service.redis.cache.CachedParticipant;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class CacheMapperTest {

    private final CacheMapper mapper = new CacheMapper() {
        @Override public CachedLiveDebate toCachedLiveDebate(DebateSessionDocument document) { return null; }
        @Override public CachedLiveDebate.Creator toCreator(UserEmbed creator) { return null; }
        @Override public CachedParticipant toCachedParticipant(ParticipantItem item) { return null; }
        @Override public CachedUserProfile toCachedUserProfile(UserProfileDocument document) { return null; }
        @Override public DebateListResponse toListResponse(CachedLiveDebate cached) { return null; }
    };

    @Test
    void joinTags_nullList_shouldReturnEmpty() {
        var result = mapper.joinTags(null);
        assertThat(result).isEmpty();
    }

    @Test
    void joinTags_emptyList_shouldReturnEmpty() {
        var result = mapper.joinTags(Collections.emptyList());
        assertThat(result).isEmpty();
    }

    @Test
    void joinTags_multipleTags_shouldReturnCommaSeparated() {
        var result = mapper.joinTags(List.of("tag1", "tag2", "tag3"));
        assertThat(result).isEqualTo("tag1,tag2,tag3");
    }

    @Test
    void joinTags_singleTag_shouldReturnSingle() {
        var result = mapper.joinTags(List.of("tag1"));
        assertThat(result).isEqualTo("tag1");
    }

    @Test
    void splitTags_null_shouldReturnEmptyList() {
        var result = mapper.splitTags(null);
        assertThat(result).isEmpty();
    }

    @Test
    void splitTags_blank_shouldReturnEmptyList() {
        var result = mapper.splitTags("   ");
        assertThat(result).isEmpty();
    }

    @Test
    void splitTags_singleTag_shouldReturnSingletonList() {
        var result = mapper.splitTags("tag1");
        assertThat(result).containsExactly("tag1");
    }

    @Test
    void splitTags_multipleTags_shouldReturnList() {
        var result = mapper.splitTags("tag1,tag2,tag3");
        assertThat(result).containsExactly("tag1", "tag2", "tag3");
    }

    @Test
    void parseInstant_null_shouldReturnNull() {
        var result = mapper.parseInstant(null);
        assertThat(result).isNull();
    }

    @Test
    void parseInstant_validInstant_shouldReturnParsed() {
        var instant = Instant.parse("2025-01-01T00:00:00Z");
        var result = mapper.parseInstant("2025-01-01T00:00:00Z");
        assertThat(result).isEqualTo(instant);
    }
}
