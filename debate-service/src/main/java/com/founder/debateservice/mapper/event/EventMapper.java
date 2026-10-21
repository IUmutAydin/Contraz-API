package com.founder.debateservice.mapper.event;

import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.MvpVote;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.Vote;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantDeclinedEvent;
import com.founder.debateservice.event.participant.ParticipantInvitedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.participant.ParticipantUnkickedEvent;
import com.founder.debateservice.event.vote.VoteCastEvent;
import com.founder.debateservice.event.vote.MvpVoteCastEvent;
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
    @Mapping(source = "debate.club.id", target = "clubId")
    @Mapping(source = "debate.club.title", target = "clubTitle")
    @Mapping(source = "debate.club.bannerRef", target = "clubBannerRef")
    DebateCreatedEvent toDebateCreatedEvent(Debate debate, Integer creatorParticipantId);

    @Mapping(source = "id", target = "debateId")
    @Mapping(target = "tags", expression = "java(debate.getTags().stream().map(t -> t.getName()).toList())")
    @Mapping(source = "club.id", target = "clubId")
    @Mapping(source = "club.title", target = "clubTitle")
    @Mapping(source = "club.bannerRef", target = "clubBannerRef")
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
    @Mapping(source = "debate.club.id", target = "clubId")
    @Mapping(source = "debate.club.title", target = "clubTitle")
    @Mapping(source = "debate.club.bannerRef", target = "clubBannerRef")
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

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.side", target = "side")
    @Mapping(source = "participant.role", target = "role")
    ParticipantLeftEvent toParticipantLeftEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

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
    @Mapping(source = "participant.side", target = "side")
    @Mapping(source = "participant.role", target = "role")
    @Mapping(source = "participant.status", target = "status")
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
    @Mapping(source = "participant.side", target = "side")
    @Mapping(source = "participant.role", target = "role")
    @Mapping(source = "participant.status", target = "status")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantModeratorRemovedEvent toParticipantModeratorRemovedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "previousSide", target = "previousSide")
    @Mapping(source = "participant.side", target = "side")
    @Mapping(source = "participant.role", target = "role")
    @Mapping(source = "participant.status", target = "status")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.debate.title", target = "debateTitle")
    ParticipantSideChangedEvent toParticipantSideChangedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile, ParticipantSide previousSide);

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

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "profile.firstName", target = "firstName")
    @Mapping(source = "profile.lastName", target = "lastName")
    @Mapping(source = "profile.username", target = "userName")
    @Mapping(source = "profile.profilePictureId", target = "profilePictureId")
    @Mapping(source = "participant.side", target = "side")
    @Mapping(source = "participant.role", target = "role")
    ParticipantUnkickedEvent toParticipantUnkickedEvent(
            DebateParticipant participant, CachedUserProfileDocument profile);

    @Mapping(source = "participant.id", target = "participantId")
    @Mapping(source = "participant.debate.id", target = "debateId")
    @Mapping(source = "participant.userId", target = "userId")
    @Mapping(source = "participant.side", target = "side")
    @Mapping(source = "participant.role", target = "role")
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

    @Mapping(source = "vote.id", target = "voteId")
    @Mapping(source = "vote.debate.id", target = "debateId")
    @Mapping(source = "vote.voterId", target = "voterId")
    @Mapping(source = "vote.candidateId", target = "candidateId")
    @Mapping(source = "previousCandidateId", target = "previousCandidateId")
    MvpVoteCastEvent toMvpVoteCastEvent(MvpVote vote, Integer previousCandidateId);
}
