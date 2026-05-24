package com.founder.debateapp.mapper;

import com.founder.debateapp.document.redis.LiveDebateDocument;
import com.founder.debateapp.document.redis.LiveParticipantDocument;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.event.DebateStartedEvent;
import com.founder.debateapp.event.DebateUpdatedEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CacheMapper {

    @Mapping(target = "id", expression = "java(event.debateId())")
    @Mapping(target = "creatorId", expression = "java(event.creatorId())")
    @Mapping(target = "createdAt", expression = "java(event.createdAt())")
    LiveDebateDocument toLiveDebateDocument(DebateStartedEvent event);

    @Mapping(target = "id", expression = "java(event.debateId())")
    @Mapping(target = "creatorId", expression = "java(event.creatorId())")
    @Mapping(target = "createdAt", expression = "java(event.createdAt())")
    LiveDebateDocument toLiveDebateDocument(DebateUpdatedEvent event);

    @Mapping(target = "id", expression = "java(debateId + \":\" + userId)")
    LiveParticipantDocument toLiveParticipantDocument(Integer debateId, Integer userId, String side, String role, String status);

    @Mapping(target = "debateId", source = "id")
    @Mapping(target = "tags", source = "tags")
    @Mapping(target = "createdAt", source = "createdAt")
    @Mapping(target = "participantCount", ignore = true)
    @Mapping(target = "creator", ignore = true)
    DebateListResponse toListResponse(LiveDebateDocument doc);

    default Instant parseInstant(String value) {
        if (value == null) return null;
        return Instant.parse(value);
    }
}
