package com.founder.debateapp.mapper;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface DebateMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "slug", ignore = true)
    @Mapping(target = "creatorId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    Debate toEntity(DebateCreateRequest request);

    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "creatorId", ignore = true)
    void updateFromRequest(DebateUpdateRequest request, @MappingTarget Debate debate);

    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "creatorId", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "slug", ignore = true)
    void patchFromRequest(DebatePatchRequest request, @MappingTarget Debate debate);

    @Mapping(source = "id", target = "id")
    @Mapping(source = "creatorId", target = "creatorId")
    @Mapping(target = "creatorFirstName", ignore = true)
    @Mapping(target = "creatorLastName", ignore = true)
    @Mapping(target = "creatorUserName", ignore = true)
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateResponse toResponse(Debate debate);

    @Mapping(source = "id", target = "id")
    @Mapping(source = "userId", target = "userId")
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
    @Mapping(source = "side", target = "side")
    @Mapping(source = "role", target = "role")
    @Mapping(source = "status", target = "status")
    @Mapping(source = "createdAt", target = "createdAt")
    ParticipantResponse toParticipantResponse(DebateParticipant participant);
}
