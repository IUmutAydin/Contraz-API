package com.founder.debateapp.mapper;

import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.Vote;
import com.founder.debateapp.event.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface EventMapper {

    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "debate.creatorId", target = "creatorId")
    @Mapping(source = "creatorParticipantId", target = "creatorParticipantId")
    @Mapping(source = "creatorFirstName", target = "creatorFirstName")
    @Mapping(source = "creatorLastName", target = "creatorLastName")
    @Mapping(source = "creatorUserName", target = "creatorUserName")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateCreatedEvent toDebateCreatedEvent(Debate debate, Integer creatorParticipantId,
                                             String creatorFirstName, String creatorLastName, String creatorUserName);

    @Mapping(source = "id", target = "debateId")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateUpdatedEvent toDebateUpdatedEvent(Debate debate);

    @Mapping(source = "id", target = "debateId")
    DebateCancelledEvent toDebateCancelledEvent(Debate debate);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantInvitedEvent toParticipantInvitedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantAcceptedEvent toParticipantAcceptedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantLeftEvent toParticipantLeftEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantJoinedEvent toParticipantJoinedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantJoinRequestedEvent toParticipantJoinRequestedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantModeratorAssignedEvent toParticipantModeratorAssignedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantModeratorRemovedEvent toParticipantModeratorRemovedEvent(DebateParticipant participant);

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

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantKickedEvent toParticipantKickedEvent(DebateParticipant participant);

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
