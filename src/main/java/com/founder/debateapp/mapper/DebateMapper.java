package com.founder.debateapp.mapper;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.entity.debate.Debate;
import org.mapstruct.*;

import java.util.stream.Collectors;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface DebateMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "slug", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "coverImageUrl", ignore = true)
    @Mapping(target = "scheduledAt", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "minUpvotesToWin", ignore = true)
    @Mapping(target = "tags", ignore = true)
    Debate toEntity(DebateCreateRequest request);

    @Mapping(target = "creatorId", expression = "java(debate.getCreator() != null ? debate.getCreator().getId() : null)")
    @Mapping(target = "tags", expression = "java(debate.getTags() != null ? debate.getTags().stream().map(t -> t.getName()).collect(java.util.stream.Collectors.toList()) : java.util.Collections.emptyList())")
    DebateResponse toResponse(Debate debate);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "slug", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "coverImageUrl", ignore = true)
    @Mapping(target = "scheduledAt", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "minUpvotesToWin", ignore = true)
    void updateFromRequest(DebateUpdateRequest request, @MappingTarget Debate debate);
}
