package com.founder.debateapp.mapper;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.event.DebateStartedEvent;
import com.founder.debateapp.event.DebateUpdatedEvent;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CacheMapper {

    @Mapping(target = "id", expression = "java(String.valueOf(event.debateId()))")
    @Mapping(target = "creatorId", expression = "java(String.valueOf(event.creatorId()))")
    @Mapping(target = "tags", expression = "java(joinTags(event.tags()))")
    @Mapping(target = "createdAt", expression = "java(event.createdAt() != null ? event.createdAt().toString() : null)")
    CachedLiveDebate toCachedLiveDebate(DebateStartedEvent event);

    @Mapping(target = "id", expression = "java(String.valueOf(event.debateId()))")
    @Mapping(target = "creatorId", expression = "java(String.valueOf(event.creatorId()))")
    @Mapping(target = "tags", expression = "java(joinTags(event.tags()))")
    @Mapping(target = "createdAt", expression = "java(event.createdAt() != null ? event.createdAt().toString() : null)")
    CachedLiveDebate toCachedLiveDebate(DebateUpdatedEvent event);

    @Mapping(source = "userName", target = "username")
    CachedUserProfile toCachedUserProfile(UserProfileDocument document);

    @Mapping(target = "debateId", expression = "java(Integer.parseInt(cached.id()))")
    @Mapping(target = "tags", expression = "java(splitTags(cached.tags()))")
    @Mapping(target = "createdAt", expression = "java(parseInstant(cached.createdAt()))")
    @Mapping(target = "participantCount", ignore = true)
    @Mapping(target = "creator", ignore = true)
    DebateListResponse toListResponse(CachedLiveDebate cached);

    default String joinTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) return "";
        return String.join(",", tags);
    }

    default List<String> splitTags(String tags) {
        if (tags == null || tags.isBlank()) return Collections.emptyList();
        return Arrays.asList(tags.split(","));
    }

    default Instant parseInstant(String value) {
        if (value == null) return null;
        return Instant.parse(value);
    }
}
