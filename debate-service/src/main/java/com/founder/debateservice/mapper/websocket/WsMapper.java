package com.founder.debateservice.mapper.websocket;

import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.participant.ParticipantUnkickedEvent;
import com.founder.debateservice.event.vote.VoteOpenedEvent;
import com.founder.debateservice.websocket.dto.WsSessionPayload;
import com.founder.debateservice.websocket.dto.WsVotePayload;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface WsMapper {

    @Mapping(source = "debateId", target = "debateId")
    @Mapping(source = "status", target = "status")
    @Mapping(source = "startedAt", target = "startedAt")
    WsSessionPayload toSessionPayload(DebateStartedEvent event);

    @Mapping(source = "debateId", target = "debateId")
    @Mapping(source = "status", target = "status")
    @Mapping(source = "endedAt", target = "endedAt")
    WsSessionPayload toSessionPayload(DebateCompletedEvent event);

    @Mapping(source = "debateId", target = "debateId")
    @Mapping(source = "status", target = "status")
    WsSessionPayload toSessionPayload(DebateCancelledEvent event);

    @Mapping(source = "debateId", target = "debateId")
    @Mapping(source = "title", target = "title")
    @Mapping(source = "status", target = "status")
    @Mapping(source = "format", target = "format")
    @Mapping(source = "visibility", target = "visibility")
    @Mapping(source = "tags", target = "tags")
    WsSessionPayload toSessionPayload(DebateUpdatedEvent event);

    @Mapping(source = "debateId", target = "debateId")
    WsSessionPayload toSessionPayload(DebateDeletedEvent event);

    @Mapping(source = "debateId", target = "debateId")
    @Mapping(source = "status", target = "status")
    @Mapping(source = "endedAt", target = "endedAt")
    WsSessionPayload toSessionPayload(DebateDepletedEvent event);

    @Mapping(source = "debateId", target = "debateId")
    @Mapping(source = "voteStatus", target = "voteStatus")
    @Mapping(source = "voteEndsAt", target = "voteEndsAt")
    WsVotePayload toWsVotePayload(VoteOpenedEvent event);

    @Mapping(source = "participantId", target = "id")
    @Mapping(source = "userId", target = "user.userId")
    @Mapping(source = "firstName", target = "user.firstName")
    @Mapping(source = "lastName", target = "user.lastName")
    @Mapping(source = "userName", target = "user.userName")
    @Mapping(source = "profilePictureId", target = "user.profilePictureId")
    @Mapping(source = "previousSide", target = "previousSide")
    @Mapping(source = "side", target = "side")
    ParticipantResponse toParticipantResponse(ParticipantSideChangedEvent event);

    @Mapping(source = "participantId", target = "id")
    @Mapping(source = "userId", target = "user.userId")
    @Mapping(source = "firstName", target = "user.firstName")
    @Mapping(source = "lastName", target = "user.lastName")
    @Mapping(source = "userName", target = "user.userName")
    @Mapping(source = "profilePictureId", target = "user.profilePictureId")
    ParticipantResponse toParticipantResponse(ParticipantLeftEvent event);

    @Mapping(source = "participantId", target = "id")
    @Mapping(source = "userId", target = "user.userId")
    @Mapping(source = "firstName", target = "user.firstName")
    @Mapping(source = "lastName", target = "user.lastName")
    @Mapping(source = "userName", target = "user.userName")
    @Mapping(source = "profilePictureId", target = "user.profilePictureId")
    ParticipantResponse toParticipantResponse(ParticipantUnkickedEvent event);

    @Mapping(source = "participantId", target = "id")
    @Mapping(source = "userId", target = "user.userId")
    @Mapping(source = "firstName", target = "user.firstName")
    @Mapping(source = "lastName", target = "user.lastName")
    @Mapping(source = "userName", target = "user.userName")
    @Mapping(source = "profilePictureId", target = "user.profilePictureId")
    ParticipantResponse toParticipantResponse(ParticipantModeratorAssignedEvent event);

    @Mapping(source = "participantId", target = "id")
    @Mapping(source = "userId", target = "user.userId")
    @Mapping(source = "firstName", target = "user.firstName")
    @Mapping(source = "lastName", target = "user.lastName")
    @Mapping(source = "userName", target = "user.userName")
    @Mapping(source = "profilePictureId", target = "user.profilePictureId")
    ParticipantResponse toParticipantResponse(ParticipantModeratorRemovedEvent event);

    default ParticipantResponse toParticipantResponse(ParticipantJoinedEvent event) {
        return new ParticipantResponse(
                event.participantId(),
                new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                        event.lastName(), event.userName(), event.profilePictureId()),
                event.side(), event.role(), event.status());
    }

    default ParticipantResponse toParticipantResponse(ParticipantJoinRequestedEvent event) {
        return new ParticipantResponse(
                event.participantId(),
                new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                        event.lastName(), event.userName(), event.profilePictureId()),
                event.side(), event.role(), event.status());
    }

    default ParticipantResponse toParticipantResponse(ParticipantAcceptedEvent event) {
        return new ParticipantResponse(
                event.participantId(),
                new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                        event.lastName(), event.userName(), event.profilePictureId()),
                event.side(), event.role(), event.status());
    }

    default ParticipantResponse toParticipantResponse(ParticipantKickedEvent event) {
        return new ParticipantResponse(
                event.participantId(),
                new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                        event.lastName(), event.userName(), event.profilePictureId()),
                event.side(), event.role(), event.status());
    }

}
