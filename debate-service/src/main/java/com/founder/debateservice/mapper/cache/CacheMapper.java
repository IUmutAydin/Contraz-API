package com.founder.debateservice.mapper.cache;

import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.dto.response.debate.DebateListResponse;
import com.founder.debateservice.dto.response.debate.ClubInfo;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CacheMapper {

    @Mapping(target = "id", expression = "java(event.debateId())")
    @Mapping(target = "creatorId", expression = "java(event.creatorId())")
    @Mapping(target = "createdAt", expression = "java(event.createdAt())")
    @Mapping(target = "clubId", expression = "java(event.clubId())")
    @Mapping(target = "clubTitle", expression = "java(event.clubTitle())")
    @Mapping(target = "clubBannerRef", expression = "java(event.clubBannerRef())")
    LiveDebateDocument toLiveDebateDocument(DebateStartedEvent event);

    @Mapping(target = "id", expression = "java(event.debateId())")
    @Mapping(target = "creatorId", expression = "java(event.creatorId())")
    @Mapping(target = "createdAt", expression = "java(event.createdAt())")
    @Mapping(target = "clubId", expression = "java(event.clubId())")
    @Mapping(target = "clubTitle", expression = "java(event.clubTitle())")
    @Mapping(target = "clubBannerRef", expression = "java(event.clubBannerRef())")
    LiveDebateDocument toLiveDebateDocument(DebateUpdatedEvent event);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateLiveDebateDocument(DebateUpdatedEvent event, @MappingTarget LiveDebateDocument doc);

    @Mapping(target = "id", expression = "java(debateId + \":\" + userId)")
    LiveParticipantDocument toLiveParticipantDocument(Integer debateId, Integer userId, String side, String role, String status);

    @Mapping(target = "debateId", source = "doc.id")
    @Mapping(target = "tags", source = "doc.tags")
    @Mapping(target = "createdAt", source = "doc.createdAt")
    @Mapping(target = "participantCount", ignore = true)
    @Mapping(target = "sideCount", ignore = true)
    @Mapping(target = "club", expression = "java(toClubInfo(doc))")
    DebateListResponse toListResponse(LiveDebateDocument doc, DebateListResponse.CreatorInfo creator);

    default ClubInfo toClubInfo(LiveDebateDocument doc) {
        if (doc == null || doc.getClubId() == null) return null;
        return ClubInfo.builder()
                .clubId(doc.getClubId())
                .title(doc.getClubTitle())
                .bannerRef(doc.getClubBannerRef())
                .build();
    }

    default Instant parseInstant(String value) {
        if (value == null) return null;
        return Instant.parse(value);
    }
}
