package com.founder.debateapp.mapper;

import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.Vote;
import com.founder.debateapp.document.redis.CachedUserProfileDocument;
import com.founder.debateapp.event.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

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

    @Mapping(source = "id", target = "debateId")
    DebateCancelledEvent toDebateCancelledEvent(Debate debate);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    ParticipantInvitedEvent toParticipantInvitedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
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
    ParticipantJoinRequestedEvent toParticipantJoinRequestedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    ParticipantModeratorAssignedEvent toParticipantModeratorAssignedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    ParticipantModeratorRemovedEvent toParticipantModeratorRemovedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "side", target = "side")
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
    ParticipantKickedEvent toParticipantKickedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantUnkickedEvent toParticipantUnkickedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantDeclinedEvent toParticipantDeclinedEvent(DebateParticipant participant);

    @Mapping(source = "vote.id", target = "voteId")
    @Mapping(source = "vote.debate.id", target = "debateId")
    @Mapping(source = "vote.voterId", target = "voterId")
    @Mapping(source = "vote.side", target = "side")
    @Mapping(source = "previousSide", target = "previousSide")
    VoteCastEvent toVoteCastEvent(Vote vote, String previousSide);
}
