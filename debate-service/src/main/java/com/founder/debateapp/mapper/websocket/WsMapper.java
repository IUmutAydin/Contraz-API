package com.founder.debateapp.mapper.websocket;

import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.event.debate.DebateCancelledEvent;
import com.founder.debateapp.event.debate.DebateCompletedEvent;
import com.founder.debateapp.event.debate.DebateDeletedEvent;
import com.founder.debateapp.event.debate.DebateDepletedEvent;
import com.founder.debateapp.event.debate.DebateStartedEvent;
import com.founder.debateapp.event.debate.DebateUpdatedEvent;
import com.founder.debateapp.event.participant.ParticipantAcceptedEvent;
import com.founder.debateapp.event.participant.ParticipantJoinedEvent;
import com.founder.debateapp.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateapp.event.participant.ParticipantKickedEvent;
import com.founder.debateapp.event.vote.VoteOpenedEvent;
import com.founder.debateapp.websocket.dto.WsSessionPayload;
import com.founder.debateapp.websocket.dto.WsVotePayload;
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
