package com.founder.debateapp.mapper;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import com.founder.debateapp.service.redis.cache.CachedParticipant;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CacheMapper {

    @Mapping(source = "debateId", target = "id")
    @Mapping(source = "creator.userId", target = "creatorId")
    @Mapping(source = "creator.firstName", target = "creatorFirstName")
    @Mapping(source = "creator.lastName", target = "creatorLastName")
    @Mapping(source = "creator.userName", target = "creatorUserName")
    @Mapping(target = "tags", expression = "java(joinTags(document.getTags()))")
    @Mapping(target = "scheduledAt", expression = "java(document.getScheduledAt() != null ? document.getScheduledAt().toString() : null)")
    @Mapping(target = "startedAt", expression = "java(document.getStartedAt() != null ? document.getStartedAt().toString() : null)")
    @Mapping(target = "createdAt", expression = "java(document.getCreatedAt() != null ? document.getCreatedAt().toString() : null)")
    CachedLiveDebate toCachedLiveDebate(DebateSessionDocument document);

    CachedParticipant toCachedParticipant(ParticipantItem item);

    @Mapping(source = "userName", target = "username")
    @Mapping(source = "firstName", target = "firstName")
    @Mapping(source = "lastName", target = "lastName")
    @Mapping(source = "profilePictureUrl", target = "avatarUrl")
    CachedUserProfile toCachedUserProfile(UserProfileDocument document);

    default String joinTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) return "";
        return String.join(",", tags);
    }
}
