package com.founder.debateservice.mapper.debate;

import com.founder.debateservice.dto.request.debate.DebateCreateRequest;
import com.founder.debateservice.dto.request.debate.DebatePatchRequest;
import com.founder.debateservice.dto.request.debate.DebateUpdateRequest;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;
import com.founder.debateservice.dto.response.debate.ClubInfo;
import com.founder.debateservice.dto.response.debate.ParticipantContextResponse;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateOutcome;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.club.Club;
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
    @Mapping(target = "creatorId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "club", ignore = true)
    Debate toEntity(DebateCreateRequest.Settings settings);

    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "creatorId", ignore = true)
    @Mapping(target = "club", ignore = true)
    void updateFromRequest(DebateUpdateRequest.Settings settings, @MappingTarget Debate debate);

    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "participants", ignore = true)
    @Mapping(target = "votes", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "creatorId", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "club", ignore = true)
    void patchFromRequest(DebatePatchRequest.Settings settings, @MappingTarget Debate debate);

    @Mapping(source = "id", target = "id")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "participantCount", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    DebateDetailResponse toResponse(Debate debate);

    @Mapping(source = "id", target = "clubId")
    ClubInfo toClubInfo(Club club);

    @Mapping(source = "id", target = "id")
    @Mapping(source = "userId", target = "user.userId")
    @Mapping(target = "user.firstName", ignore = true)
    @Mapping(target = "user.lastName", ignore = true)
    @Mapping(target = "user.userName", ignore = true)
    @Mapping(target = "user.profilePictureId", ignore = true)
    ParticipantResponse toParticipantResponse(DebateParticipant participant);

    ParticipantContextResponse toParticipantContextResponse(DebateParticipant participant);

    DebateDetailResponse.Outcome toOutcome(DebateOutcome outcome);

    @Mapping(source = "totalVotesCast", target = "totalVotes")
    @Mapping(target = "voteStatus", ignore = true)
    @Mapping(target = "voteEndsAt", ignore = true)
    VoteCountResponse toVoteCountResponse(DebateOutcome outcome);
}
