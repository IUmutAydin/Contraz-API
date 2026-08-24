package com.founder.debateapp.mapper;

import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.Vote;
import com.founder.debateapp.document.redis.CachedUserProfileDocument;
import com.founder.debateapp.event.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface EventMapper {

    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "debate.creatorId", target = "creatorId")
    @Mapping(source = "creatorParticipantId", target = "creatorParticipantId")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateCreatedEvent toDebateCreatedEvent(Debate debate, Integer creatorParticipantId);

    @Mapping(source = "id", target = "debateId")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateUpdatedEvent toDebateUpdatedEvent(Debate debate);

    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(target = "status", constant = "CANCELLED")
    @Mapping(source = "recipientUserIds", target = "recipientUserIds")
    DebateCancelledEvent toDebateCancelledEvent(Debate debate, List<Integer> recipientUserIds);

    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(target = "status", constant = "LIVE")
    @Mapping(source = "startedAt", target = "startedAt")
    @Mapping(source = "recipientUserIds", target = "recipientUserIds")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateStartedEvent toDebateStartedEvent(Debate debate, Instant startedAt, List<Integer> recipientUserIds);

    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(target = "status", constant = "COMPLETED")
    @Mapping(source = "endedAt", target = "endedAt")
    @Mapping(source = "recipientUserIds", target = "recipientUserIds")
    DebateCompletedEvent toDebateCompletedEvent(Debate debate, Instant endedAt, List<Integer> recipientUserIds);

    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(target = "status", constant = "DEPLETED")
    @Mapping(source = "endedAt", target = "endedAt")
    @Mapping(source = "recipientUserIds", target = "recipientUserIds")
    DebateDepletedEvent toDebateDepletedEvent(Debate debate, Instant endedAt, List<Integer> recipientUserIds);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantInvitedEvent toParticipantInvitedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantAcceptedEvent toParticipantAcceptedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantLeftEvent toParticipantLeftEvent(DebateParticipant participant);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    ParticipantJoinedEvent toParticipantJoinedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "recipientUserIds", target = "recipientUserIds")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantJoinRequestedEvent toParticipantJoinRequestedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile,
            List<Integer> recipientUserIds);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantModeratorAssignedEvent toParticipantModeratorAssignedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantModeratorRemovedEvent toParticipantModeratorRemovedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "participant.side", target = "side")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantSideChangedEvent toParticipantSideChangedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "voteId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "voterId", target = "voterId")
    @Mapping(target = "previousSide", expression = "java(null)")
    VoteCastEvent toVoteCastEvent(Vote vote);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantKickedEvent toParticipantKickedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantUnkickedEvent toParticipantUnkickedEvent(DebateParticipant participant);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "participant.status", target = "status")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "recipientUserIds", target = "recipientUserIds")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantDeclinedEvent toParticipantDeclinedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile,
            List<Integer> recipientUserIds);

    @Mapping(source = "vote.id", target = "voteId")
    @Mapping(source = "vote.debate.id", target = "debateId")
    @Mapping(source = "vote.voterId", target = "voterId")
    @Mapping(source = "vote.side", target = "side")
    @Mapping(source = "previousSide", target = "previousSide")
    VoteCastEvent toVoteCastEvent(Vote vote, String previousSide);
}
