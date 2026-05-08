package com.founder.debateapp.mapper;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.Vote;
import com.founder.debateapp.event.kafka.UserCreatedEvent;
import com.founder.debateapp.event.kafka.UserUpdatedEvent;
import com.founder.debateapp.event.sync.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface EventMapper {

    @Mapping(source = "id", target = "debateId")
    @Mapping(source = "creatorId", target = "creatorId")
    @Mapping(target = "creatorFirstName", ignore = true)
    @Mapping(target = "creatorLastName", ignore = true)
    @Mapping(target = "creatorUserName", ignore = true)
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateCreatedEvent toDebateCreatedEvent(Debate debate);

    @Mapping(source = "id", target = "debateId")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateUpdatedEvent toDebateUpdatedEvent(Debate debate);

    @Mapping(source = "id", target = "debateId")
    DebateCancelledEvent toDebateCancelledEvent(Debate debate);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
    ParticipantInvitedEvent toParticipantInvitedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
    ParticipantAcceptedEvent toParticipantAcceptedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    ParticipantLeftEvent toParticipantLeftEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
    ParticipantJoinedEvent toParticipantJoinedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
    ParticipantJoinRequestedEvent toParticipantJoinRequestedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
    ParticipantModeratorAssignedEvent toParticipantModeratorAssignedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "userId", target = "userId")
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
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
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "userName", ignore = true)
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

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    @Mapping(target = "deleted", expression = "java(false)")
    UserProfileDocument toUserProfileDocument(UserCreatedEvent event);

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    UserProfileDocument toUserProfileDocument(UserUpdatedEvent event);
}
