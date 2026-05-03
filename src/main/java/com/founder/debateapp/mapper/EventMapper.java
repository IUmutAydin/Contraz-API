package com.founder.debateapp.mapper;

import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.Vote;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.entity.user.UserProfile;
import com.founder.debateapp.service.sync.event.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface EventMapper {

    @Mapping(source = "id", target = "userId")
    @Mapping(target = "userName", expression = "java(user.getUserNameField())")
    UserCreatedEvent toUserCreatedEvent(User user);

    @Mapping(source = "id", target = "userId")
    @Mapping(target = "userName", expression = "java(user.getUserNameField())")
    UserUpdatedEvent toUserUpdatedEvent(User user);

    @Mapping(source = "id", target = "userId")
    UserSoftDeletedEvent toUserSoftDeletedEvent(User user);

    @Mapping(source = "id", target = "userId")
    UserDeletedEvent toUserDeletedEvent(User user);

    @Mapping(source = "user.id", target = "userId")
    ProfileCreatedEvent toProfileCreatedEvent(UserProfile profile);

    @Mapping(source = "user.id", target = "userId")
    ProfileUpdatedEvent toProfileUpdatedEvent(UserProfile profile);

    @Mapping(source = "id", target = "debateId")
    @Mapping(source = "creator.id", target = "creatorId")
    @Mapping(source = "creator.firstName", target = "creatorFirstName")
    @Mapping(source = "creator.lastName", target = "creatorLastName")
    @Mapping(target = "creatorUserName", expression = "java(debate.getCreator().getUserNameField())")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateCreatedEvent toDebateCreatedEvent(Debate debate);

    @Mapping(source = "id", target = "debateId")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    DebateUpdatedEvent toDebateUpdatedEvent(Debate debate);

    @Mapping(source = "id", target = "debateId")
    DebateCancelledEvent toDebateCancelledEvent(Debate debate);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(target = "userName", expression = "java(participant.getUser().getUserNameField())")
    ParticipantInvitedEvent toParticipantInvitedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(target = "userName", expression = "java(participant.getUser().getUserNameField())")
    ParticipantAcceptedEvent toParticipantAcceptedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    ParticipantLeftEvent toParticipantLeftEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(target = "userName", expression = "java(participant.getUser().getUserNameField())")
    ParticipantJoinedEvent toParticipantJoinedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(target = "userName", expression = "java(participant.getUser().getUserNameField())")
    ParticipantJoinRequestedEvent toParticipantJoinRequestedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(target = "userName", expression = "java(participant.getUser().getUserNameField())")
    ParticipantModeratorAssignedEvent toParticipantModeratorAssignedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "user.firstName", target = "firstName")
    @Mapping(source = "user.lastName", target = "lastName")
    @Mapping(target = "userName", expression = "java(participant.getUser().getUserNameField())")
    ParticipantModeratorRemovedEvent toParticipantModeratorRemovedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "participantId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "user.id", target = "userId")
    @Mapping(source = "side", target = "side")
    ParticipantSideChangedEvent toParticipantSideChangedEvent(DebateParticipant participant);

    @Mapping(source = "id", target = "voteId")
    @Mapping(source = "debate.id", target = "debateId")
    @Mapping(source = "voter.id", target = "voterId")
    @Mapping(target = "previousSide", expression = "java(null)")
    VoteCastEvent toVoteCastEvent(Vote vote);

    @Mapping(source = "vote.id", target = "voteId")
    @Mapping(source = "vote.debate.id", target = "debateId")
    @Mapping(source = "vote.voter.id", target = "voterId")
    @Mapping(source = "vote.side", target = "side")
    @Mapping(source = "previousSide", target = "previousSide")
    VoteCastEvent toVoteCastEvent(Vote vote, String previousSide);
}
