package com.founder.debateapp.mapper;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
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

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE, uses = DocumentMapper.class)
public interface EventMapper {

    @Mapping(source = "id", target = "debateId")
    @Mapping(source = "creatorId", target = "creatorId")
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

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    @Mapping(target = "deleted", expression = "java(false)")
    UserProfileDocument toUserProfileDocument(UserCreatedEvent event);

    @Mapping(source = "userId", target = "userId")
    @Mapping(source = "enabled", target = "enabled")
    UserProfileDocument toUserProfileDocument(UserUpdatedEvent event);

    @Mapping(source = "event.debateId", target = "debateId")
    @Mapping(source = "event.title", target = "title")
    @Mapping(source = "event.slug", target = "slug")
    @Mapping(source = "event.description", target = "description")
    @Mapping(source = "event.topic", target = "topic")
    @Mapping(source = "event.status", target = "status")
    @Mapping(source = "event.format", target = "format")
    @Mapping(source = "event.visibility", target = "visibility")
    @Mapping(source = "event.language", target = "language")
    @Mapping(source = "event.maxParticipants", target = "maxParticipants")
    @Mapping(source = "event.scheduledAt", target = "scheduledAt")
    @Mapping(source = "event.durationMinutes", target = "durationMinutes")
    @Mapping(source = "event.coverImageUrl", target = "coverImageUrl")
    @Mapping(source = "event.rules", target = "rules")
    @Mapping(source = "event.tags", target = "tags")
    @Mapping(source = "creator", target = "creator")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "startedAt", ignore = true)
    @Mapping(target = "endedAt", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    DebateSessionDocument toDebateSessionDocument(DebateCreatedEvent event, UserEmbed creator);

    @Mapping(source = "event.participantId", target = "participantId")
    @Mapping(source = "user", target = "user")
    @Mapping(source = "event.side", target = "side")
    @Mapping(source = "event.role", target = "role")
    @Mapping(source = "event.status", target = "status")
    ParticipantItem toParticipantItem(ParticipantJoinedEvent event, UserEmbed user);

    @Mapping(source = "event.participantId", target = "participantId")
    @Mapping(source = "user", target = "user")
    @Mapping(source = "event.side", target = "side")
    @Mapping(source = "event.role", target = "role")
    @Mapping(source = "event.status", target = "status")
    ParticipantItem toParticipantItem(ParticipantInvitedEvent event, UserEmbed user);

    @Mapping(source = "event.participantId", target = "participantId")
    @Mapping(source = "user", target = "user")
    @Mapping(source = "event.side", target = "side")
    @Mapping(source = "event.role", target = "role")
    @Mapping(source = "event.status", target = "status")
    ParticipantItem toParticipantItem(ParticipantAcceptedEvent event, UserEmbed user);

    @Mapping(source = "event.participantId", target = "participantId")
    @Mapping(source = "user", target = "user")
    @Mapping(source = "event.side", target = "side")
    @Mapping(source = "event.role", target = "role")
    @Mapping(source = "event.status", target = "status")
    ParticipantItem toParticipantItem(ParticipantJoinRequestedEvent event, UserEmbed user);

    @Mapping(source = "event.participantId", target = "participantId")
    @Mapping(source = "user", target = "user")
    @Mapping(source = "event.side", target = "side")
    @Mapping(source = "event.role", target = "role")
    @Mapping(source = "event.status", target = "status")
    ParticipantItem toParticipantItem(ParticipantKickedEvent event, UserEmbed user);
}
