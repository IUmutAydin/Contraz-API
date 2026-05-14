package com.founder.debateapp.mapper;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import com.founder.debateapp.service.redis.cache.CachedParticipant;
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

    @Mapping(source = "debateId", target = "id")
    @Mapping(target = "tags", expression = "java(joinTags(document.getTags()))")
    @Mapping(target = "scheduledAt", expression = "java(document.getScheduledAt() != null ? document.getScheduledAt().toString() : null)")
    @Mapping(target = "startedAt", expression = "java(document.getStartedAt() != null ? document.getStartedAt().toString() : null)")
    @Mapping(target = "createdAt", expression = "java(document.getCreatedAt() != null ? document.getCreatedAt().toString() : null)")
    CachedLiveDebate toCachedLiveDebate(DebateSessionDocument document);

    CachedLiveDebate.Creator toCreator(com.founder.debateapp.document.debate.embed.UserEmbed creator);

    CachedParticipant toCachedParticipant(ParticipantItem item);

    @Mapping(source = "userName", target = "username")
    @Mapping(source = "firstName", target = "firstName")
    @Mapping(source = "lastName", target = "lastName")
    @Mapping(source = "profilePictureId", target = "profilePictureId")
    CachedUserProfile toCachedUserProfile(UserProfileDocument document);

    @Mapping(source = "creator", target = "creator")
    @Mapping(target = "debateId", expression = "java(Integer.parseInt(cached.id()))")
    @Mapping(target = "tags", expression = "java(splitTags(cached.tags()))")
    @Mapping(target = "scheduledAt", expression = "java(parseInstant(cached.scheduledAt()))")
    @Mapping(target = "startedAt", expression = "java(parseInstant(cached.startedAt()))")
    @Mapping(target = "createdAt", expression = "java(parseInstant(cached.createdAt()))")
    @Mapping(target = "participantCount", ignore = true)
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
