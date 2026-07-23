package com.founder.debateapp.mapper;

import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.event.*;
import com.founder.debateapp.websocket.dto.WsNotification;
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

    default ParticipantResponse toParticipantResponse(ParticipantAcceptedEvent event) {
        return new ParticipantResponse(
                event.participantId(),
                new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                        event.lastName(), event.userName(), event.profilePictureId()),
                event.side(), event.role(), event.status());
    }

    default ParticipantResponse toParticipantResponse(ParticipantInvitedEvent event) {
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

    default ParticipantResponse toParticipantResponse(ParticipantJoinRequestedEvent event) {
        return new ParticipantResponse(
                event.participantId(),
                new ParticipantResponse.UserInfo(event.userId(), event.firstName(),
                        event.lastName(), event.userName(), event.profilePictureId()),
                event.side(), event.role(), event.status());
    }

    default WsNotification toNotification(ParticipantInvitedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .firstName(event.firstName())
                .lastName(event.lastName())
                .userName(event.userName())
                .profilePictureId(event.profilePictureId())
                .side(event.side())
                .role(event.role())
                .status(event.status())
                .build();
    }

    default WsNotification toNotification(ParticipantJoinRequestedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .firstName(event.firstName())
                .lastName(event.lastName())
                .userName(event.userName())
                .profilePictureId(event.profilePictureId())
                .side(event.side())
                .role(event.role())
                .status(event.status())
                .build();
    }

    default WsNotification toNotification(ParticipantDeclinedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .status(event.status())
                .build();
    }

    default WsNotification toNotification(ParticipantAcceptedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .firstName(event.firstName())
                .lastName(event.lastName())
                .userName(event.userName())
                .profilePictureId(event.profilePictureId())
                .side(event.side())
                .role(event.role())
                .status(event.status())
                .build();
    }

    default WsNotification toNotification(ParticipantKickedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .firstName(event.firstName())
                .lastName(event.lastName())
                .userName(event.userName())
                .profilePictureId(event.profilePictureId())
                .side(event.side())
                .role(event.role())
                .status(event.status())
                .build();
    }

    default WsNotification toNotification(ParticipantModeratorAssignedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .firstName(event.firstName())
                .lastName(event.lastName())
                .userName(event.userName())
                .profilePictureId(event.profilePictureId())
                .role(event.role())
                .build();
    }

    default WsNotification toNotification(ParticipantModeratorRemovedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .firstName(event.firstName())
                .lastName(event.lastName())
                .userName(event.userName())
                .profilePictureId(event.profilePictureId())
                .role(event.role())
                .build();
    }

    default WsNotification toNotification(ParticipantSideChangedEvent event) {
        return WsNotification.builder()
                .participantId(event.participantId())
                .userId(event.userId())
                .side(event.side())
                .build();
    }
}
