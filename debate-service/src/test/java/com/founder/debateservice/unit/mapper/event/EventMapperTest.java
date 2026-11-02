package com.founder.debateservice.unit.mapper.event;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.MvpVote;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.mapper.event.EventMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventMapperTest {

    private final EventMapper mapper = Mappers.getMapper(EventMapper.class);

    @Test
    void toParticipantJoinedEvent_profileSnapshot_shouldMapProfileFields() {
        var participant = DebateParticipant.builder()
                .id(5)
                .debate(Debate.builder().id(10).build())
                .userId(20)
                .side(ParticipantSide.FOR)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.ACCEPTED)
                .build();
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .firstName("Jane")
                .lastName("Doe")
                .username("janedoe")
                .profilePictureId("picture-20")
                .build();

        var event = mapper.toParticipantJoinedEvent(participant, profile);

        assertThat(event.participantId()).isEqualTo(5);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(20);
        assertThat(event.firstName()).isEqualTo("Jane");
        assertThat(event.lastName()).isEqualTo("Doe");
        assertThat(event.userName()).isEqualTo("janedoe");
        assertThat(event.profilePictureId()).isEqualTo("picture-20");
        assertThat(event.side()).isEqualTo("FOR");
        assertThat(event.role()).isEqualTo("PARTICIPANT");
        assertThat(event.status()).isEqualTo("ACCEPTED");
    }

    @ParameterizedTest
    @CsvSource({"FOR, AGAINST", "FOR, OBSERVER", "OBSERVER, FOR", "OBSERVER, AGAINST"})
    void toParticipantSideChangedEvent_validTransition_shouldMapPreviousAndNewSides(
            ParticipantSide previousSide, ParticipantSide newSide) {
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .firstName("Jane")
                .lastName("Doe")
                .username("janedoe")
                .profilePictureId("picture-20")
                .build();
        var participant = DebateParticipant.builder()
                .id(5)
                .debate(Debate.builder().id(10).title("Test Debate").build())
                .userId(20)
                .side(newSide)
                .build();

        var event = mapper.toParticipantSideChangedEvent(participant, profile, previousSide);

        assertThat(event.participantId()).isEqualTo(5);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(20);
        assertThat(event.firstName()).isEqualTo("Jane");
        assertThat(event.lastName()).isEqualTo("Doe");
        assertThat(event.userName()).isEqualTo("janedoe");
        assertThat(event.profilePictureId()).isEqualTo("picture-20");
        assertThat(event.previousSide()).isEqualTo(previousSide.name());
        assertThat(event.side()).isEqualTo(newSide.name());
        assertThat(event.role()).isEqualTo("PARTICIPANT");
        assertThat(event.status()).isEqualTo("INVITED");
        assertThat(event.debateTitle()).isEqualTo("Test Debate");
    }

    @Test
    void participantStateEvents_shouldMapCurrentSideRoleAndStatus() {
        var participant = DebateParticipant.builder()
                .id(5)
                .debate(Debate.builder().id(10).title("Test Debate").build())
                .userId(20)
                .side(ParticipantSide.FOR)
                .role(ParticipantRole.MODERATOR)
                .status(ParticipantStatus.ACCEPTED)
                .build();
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .firstName("Jane")
                .lastName("Doe")
                .username("janedoe")
                .profilePictureId("picture-20")
                .build();

        var assigned = mapper.toParticipantModeratorAssignedEvent(participant, profile);
        assertThat(assigned.side()).isEqualTo("FOR");
        assertThat(assigned.role()).isEqualTo("MODERATOR");
        assertThat(assigned.status()).isEqualTo("ACCEPTED");
        assertThat(assigned.firstName()).isEqualTo("Jane");
        assertThat(assigned.profilePictureId()).isEqualTo("picture-20");

        participant.setRole(ParticipantRole.PARTICIPANT);
        var removed = mapper.toParticipantModeratorRemovedEvent(participant, profile);
        assertThat(removed.side()).isEqualTo("FOR");
        assertThat(removed.role()).isEqualTo("PARTICIPANT");
        assertThat(removed.status()).isEqualTo("ACCEPTED");

        participant.setSide(ParticipantSide.OBSERVER);
        participant.setStatus(ParticipantStatus.DECLINED);
        var declined = mapper.toParticipantDeclinedEvent(participant, profile, List.of(1));
        assertThat(declined.side()).isEqualTo("OBSERVER");
        assertThat(declined.role()).isEqualTo("PARTICIPANT");
        assertThat(declined.status()).isEqualTo("DECLINED");

        participant.setStatus(ParticipantStatus.LEFT);
        participant.setRole(ParticipantRole.CREATOR);
        var left = mapper.toParticipantLeftEvent(participant, profile);
        participant.setRole(ParticipantRole.PARTICIPANT);
        var unkicked = mapper.toParticipantUnkickedEvent(participant, profile);
        assertThat(left.side()).isEqualTo("OBSERVER");
        assertThat(left.role()).isEqualTo("CREATOR");
        assertThat(left.status()).isEqualTo("LEFT");
        assertThat(left.firstName()).isEqualTo("Jane");
        assertThat(left.lastName()).isEqualTo("Doe");
        assertThat(left.userName()).isEqualTo("janedoe");
        assertThat(left.profilePictureId()).isEqualTo("picture-20");
        assertThat(unkicked.side()).isEqualTo("OBSERVER");
        assertThat(unkicked.role()).isEqualTo("PARTICIPANT");
        assertThat(unkicked.status()).isEqualTo("LEFT");
        assertThat(unkicked.firstName()).isEqualTo("Jane");
        assertThat(unkicked.lastName()).isEqualTo("Doe");
        assertThat(unkicked.userName()).isEqualTo("janedoe");
        assertThat(unkicked.profilePictureId()).isEqualTo("picture-20");
    }

    @Test
    void toParticipantInvitedEvent_shouldMapParticipantProfileAndRoomContext() {
        var debate = Debate.builder()
                .id(10)
                .title("Test Debate")
                .creatorId(1)
                .build();
        var participant = DebateParticipant.builder()
                .id(5)
                .debate(debate)
                .userId(20)
                .side(ParticipantSide.OBSERVER)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.INVITED)
                .build();
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .firstName("Jane")
                .lastName("Doe")
                .username("janedoe")
                .profilePictureId("picture-20")
                .build();

        var event = mapper.toParticipantInvitedEvent(participant, profile);

        assertThat(event.participantId()).isEqualTo(5);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(20);
        assertThat(event.firstName()).isEqualTo("Jane");
        assertThat(event.lastName()).isEqualTo("Doe");
        assertThat(event.userName()).isEqualTo("janedoe");
        assertThat(event.profilePictureId()).isEqualTo("picture-20");
        assertThat(event.side()).isEqualTo("OBSERVER");
        assertThat(event.role()).isEqualTo("PARTICIPANT");
        assertThat(event.status()).isEqualTo("INVITED");
        assertThat(event.debateTitle()).isEqualTo("Test Debate");
    }

    @Test
    void toParticipantJoinRequestedEvent_shouldMapRecipientsAndRoomContext() {
        var debate = Debate.builder()
                .id(10)
                .title("Request Debate")
                .build();
        var participant = DebateParticipant.builder()
                .id(6)
                .debate(debate)
                .userId(20)
                .side(ParticipantSide.OBSERVER)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.JOIN_REQUESTED)
                .build();
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .firstName("Jane")
                .lastName("Doe")
                .username("janedoe")
                .profilePictureId("picture-20")
                .build();

        var event = mapper.toParticipantJoinRequestedEvent(participant, profile, List.of(1, 2));

        assertThat(event.recipientUserIds()).containsExactly(1, 2);
        assertThat(event.userId()).isEqualTo(20);
        assertThat(event.debateTitle()).isEqualTo("Request Debate");
    }

    @Test
    void toDebateCompletedEvent_shouldMapRoomContextAndRecipients() {
        var debate = Debate.builder()
                .id(10)
                .title("Completed Debate")
                .format(DebateFormat.ONE_VS_ONE)
                .visibility(DebateVisibility.PUBLIC)
                .build();

        var event = mapper.toDebateCompletedEvent(
                debate, Instant.parse("2026-08-23T12:00:00Z"), List.of(1, 2));

        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.status()).isEqualTo("COMPLETED");
        assertThat(event.title()).isEqualTo("Completed Debate");
        assertThat(event.format()).isEqualTo("ONE_VS_ONE");
        assertThat(event.visibility()).isEqualTo("PUBLIC");
        assertThat(event.recipientUserIds()).containsExactly(1, 2);
    }

    @Test
    void toDebateCreatedEvent_shouldMapClubIdTitleAndBanner() {
        var debate = Debate.builder()
                .id(10)
                .title("Club Debate")
                .creatorId(42)
                .format(DebateFormat.ONE_VS_ONE)
                .visibility(DebateVisibility.CLUB)
                .club(Club.builder().id(7).title("Club").bannerRef("banner-7").build())
                .build();

        var event = mapper.toDebateCreatedEvent(debate, 20);

        assertThat(event.clubId()).isEqualTo(7);
        assertThat(event.clubTitle()).isEqualTo("Club");
        assertThat(event.clubBannerRef()).isEqualTo("banner-7");
    }

    @Test
    void toDebateUpdatedEvent_withoutClub_shouldKeepClubSnapshotNull() {
        var debate = Debate.builder()
                .id(10)
                .title("Public Debate")
                .creatorId(42)
                .format(DebateFormat.ONE_VS_ONE)
                .visibility(DebateVisibility.PUBLIC)
                .build();

        var event = mapper.toDebateUpdatedEvent(debate);

        assertThat(event.clubId()).isNull();
        assertThat(event.clubTitle()).isNull();
        assertThat(event.clubBannerRef()).isNull();
    }

    @Test
    void toDebateCreatedEvent_shouldMapMaxDebatersFromEntity() {
        var debate = Debate.builder()
                .id(10)
                .title("Debate")
                .maxParticipants(50)
                .maxDebaters(12)
                .build();

        var event = mapper.toDebateCreatedEvent(debate, 1);

        assertThat(event.maxParticipants()).isEqualTo(50);
        assertThat(event.maxDebaters()).isEqualTo(12);
    }

    @Test
    void toDebateUpdatedEvent_shouldMapMaxDebatersFromEntity() {
        var debate = Debate.builder()
                .id(10)
                .title("Debate")
                .maxParticipants(50)
                .maxDebaters(12)
                .build();

        var event = mapper.toDebateUpdatedEvent(debate);

        assertThat(event.maxParticipants()).isEqualTo(50);
        assertThat(event.maxDebaters()).isEqualTo(12);
    }

    @Test
    void toMvpVoteCastEvent_changedVote_shouldMapVoteAndPreviousCandidate() {
        var vote = MvpVote.builder()
                .id(7)
                .debate(Debate.builder().id(10).build())
                .voterId(20)
                .candidateId(30)
                .build();

        var event = mapper.toMvpVoteCastEvent(vote, 25);

        assertThat(event.voteId()).isEqualTo(7);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.voterId()).isEqualTo(20);
        assertThat(event.candidateId()).isEqualTo(30);
        assertThat(event.previousCandidateId()).isEqualTo(25);
    }

    @Test
    void toMvpVoteCastEvent_newVote_shouldKeepPreviousCandidateNull() {
        var vote = MvpVote.builder()
                .id(8)
                .debate(Debate.builder().id(11).build())
                .voterId(21)
                .candidateId(31)
                .build();

        var event = mapper.toMvpVoteCastEvent(vote, null);

        assertThat(event.voteId()).isEqualTo(8);
        assertThat(event.debateId()).isEqualTo(11);
        assertThat(event.voterId()).isEqualTo(21);
        assertThat(event.candidateId()).isEqualTo(31);
        assertThat(event.previousCandidateId()).isNull();
    }
}
