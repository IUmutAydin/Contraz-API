package com.founder.debateservice.unit.service;

import com.founder.debateservice.dto.request.debate.DebateCreateRequest;
import com.founder.debateservice.dto.request.debate.DebatePatchRequest;
import com.founder.debateservice.dto.request.debate.DebateUpdateRequest;
import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.exception.error.club.ClubException;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.debate.TagRepository;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.debate.DebateService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubScopeDebateServiceTest {

    private static final Integer DEBATE_ID = 10;
    private static final Integer CREATOR_ID = 42;
    private static final Integer CLUB_ID = 7;

    @Mock
    private DebateRepository debateRepository;
    @Mock
    private DebateParticipantRepository participantRepository;
    @Mock
    private DebateOutcomeRepository outcomeRepository;
    @Mock
    private TagRepository tagRepository;
    @Mock
    private DebateMapper debateMapper;
    @Mock
    private EventMapper eventMapper;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private DebateServiceHelper helper;
    @Mock
    private ClubMembershipRepository clubMembershipRepository;

    @InjectMocks
    private DebateService debateService;

    @Test
    void create_clubDebateRequiresAcceptedClubMembershipAndCarriesClubReference() {
        var club = club(CLUB_ID);
        var debate = debate(null, DebateVisibility.CLUB);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        when(helper.findAcceptedClub(CLUB_ID, CREATOR_ID)).thenReturn(Optional.of(club));
        stubCreatePersistence(debate);

        var result = debateService.create(CREATOR_ID, createSettings(DebateVisibility.CLUB, CLUB_ID));

        assertThat(result).isNotNull();
        assertThat(debate.getClub()).isSameAs(club);
        verify(helper).findAcceptedClub(CLUB_ID, CREATOR_ID);
        verify(participantRepository).save(any());
        verify(outboxHelper).saveOutbox(eq(String.valueOf(DEBATE_ID)), eq("debate"),
                eq(EventType.DEBATE_CREATED), any());
    }

    @Test
    void create_clubDebateWithoutAcceptedMembershipIsDenied() {
        var debate = debate(null, DebateVisibility.CLUB);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        when(helper.findAcceptedClub(CLUB_ID, CREATOR_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> debateService.create(CREATOR_ID,
                createSettings(DebateVisibility.CLUB, CLUB_ID)))
                .isInstanceOf(ClubException.class);
        verify(debateRepository, never()).save(any(Debate.class));
        verifyNoParticipantSave();
    }

    @Test
    void create_publicDebateMayKeepClubReferenceWithoutVisibilityConstraint() {
        var club = club(CLUB_ID);
        var debate = debate(null, DebateVisibility.PUBLIC);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        when(helper.findAcceptedClub(CLUB_ID, CREATOR_ID)).thenReturn(Optional.of(club));
        stubCreatePersistence(debate);

        debateService.create(CREATOR_ID, createSettings(DebateVisibility.PUBLIC, CLUB_ID));

        assertThat(debate.getClub()).isSameAs(club);
    }

    @Test
    void update_doesNotAllowChangingClubId() {
        var debate = debate(DEBATE_ID, DebateVisibility.CLUB);
        debate.setClub(club(CLUB_ID));
        when(helper.findActiveById(DEBATE_ID)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Updated", null, DebateFormat.TEAM, DebateVisibility.CLUB, "en", 4,
                null, null, 60, null, List.of(), CLUB_ID + 1));

        assertThatThrownBy(() -> debateService.update(DEBATE_ID, CREATOR_ID, request))
                .isInstanceOf(ClubException.class);
        verify(debateMapper, never()).updateFromRequest(any(), any());
        verify(debateRepository, never()).save(any(Debate.class));
    }

    @Test
    void update_withSameClubIdKeepsClubAndPublishesUpdate() {
        var debate = debate(DEBATE_ID, DebateVisibility.CLUB);
        debate.setClub(club(CLUB_ID));
        when(helper.findActiveById(DEBATE_ID)).thenReturn(debate);
        when(debateMapper.toResponse(debate)).thenReturn(null);

        debateService.update(DEBATE_ID, CREATOR_ID, new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Updated", null, DebateFormat.TEAM, DebateVisibility.CLUB, "en", 4,
                null, null, 60, null, List.of(), CLUB_ID)));

        assertThat(debate.getClub().getId()).isEqualTo(CLUB_ID);
        verify(debateRepository).save(debate);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(DEBATE_ID)), eq("debate"),
                eq(EventType.DEBATE_UPDATED), any());
    }

    @Test
    void patch_doesNotAllowChangingClubId() {
        var debate = debate(DEBATE_ID, DebateVisibility.CLUB);
        debate.setClub(club(CLUB_ID));
        when(helper.findActiveById(DEBATE_ID)).thenReturn(debate);
        var request = new DebatePatchRequest(new DebatePatchRequest.Settings(
                "Patched", null, null, null, null, null, null, null, null, null, null, CLUB_ID + 1));

        assertThatThrownBy(() -> debateService.patch(DEBATE_ID, CREATOR_ID, request))
                .isInstanceOf(ClubException.class);
        verify(debateMapper, never()).patchFromRequest(any(), any());
        verify(debateRepository, never()).save(any(Debate.class));
    }

    @Test
    void patch_withSameClubIdDoesNotResolveClubAgain() {
        var debate = debate(DEBATE_ID, DebateVisibility.CLUB);
        debate.setClub(club(CLUB_ID));
        when(helper.findActiveById(DEBATE_ID)).thenReturn(debate);
        when(debateMapper.toResponse(debate)).thenReturn(null);

        debateService.patch(DEBATE_ID, CREATOR_ID, new DebatePatchRequest(new DebatePatchRequest.Settings(
                "Patched", null, null, null, null, null, null, null, null, null, null, CLUB_ID)));

        verify(helper, never()).findAcceptedClub(anyInt(), anyInt());
        verify(debateRepository).save(debate);
        verify(outboxHelper).saveOutbox(eq(String.valueOf(DEBATE_ID)), eq("debate"),
                eq(EventType.DEBATE_UPDATED), any());
    }

    @Test
    void start_clubMembersAreIncludedInLifecycleRecipientsWithoutDuplicates() {
        var debate = debate(DEBATE_ID, DebateVisibility.CLUB);
        debate.setClub(club(CLUB_ID));
        when(helper.findActiveById(DEBATE_ID)).thenReturn(debate);
        when(debateRepository.startIfValid(eq(DEBATE_ID), any(Instant.class))).thenReturn(1);
        when(participantRepository.findAcceptedUserIdsByDebateId(DEBATE_ID)).thenReturn(List.of(CREATOR_ID, 100));
        when(clubMembershipRepository.findUserIdsByClubIdAndStatus(CLUB_ID, ClubMembershipStatus.ACCEPTED))
                .thenReturn(List.of(100, 200));

        debateService.start(DEBATE_ID, CREATOR_ID);

        var recipients = ArgumentCaptor.forClass(List.class);
        verify(eventMapper).toDebateStartedEvent(eq(debate), any(Instant.class), recipients.capture());
        assertThat(recipients.getValue()).containsExactly(CREATOR_ID, 100, 200);
    }

    @Test
    void create_clubVisibilityWithoutClubReferenceIsRejected() {
        var debate = debate(null, DebateVisibility.CLUB);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);

        assertThatThrownBy(() -> debateService.create(CREATOR_ID,
                createSettings(DebateVisibility.CLUB, null)))
                .isInstanceOf(ClubException.class);
    }

    private void stubCreatePersistence(Debate debate) {
        when(debateRepository.save(debate)).thenAnswer(invocation -> {
            debate.setId(DEBATE_ID);
            return debate;
        });
        when(participantRepository.save(any())).thenAnswer(invocation -> {
            var participant = invocation.getArgument(0, com.founder.debateservice.entity.debate.DebateParticipant.class);
            participant.setId(100);
            return participant;
        });
        when(debateMapper.toResponse(debate)).thenReturn(
                com.founder.debateservice.dto.response.debate.DebateDetailResponse.builder()
                        .id(DEBATE_ID).build());
    }

    private DebateCreateRequest createSettings(DebateVisibility visibility, Integer clubId) {
        return new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Club Debate", "Description", DebateFormat.ONE_VS_ONE, visibility,
                "tr", 2, null, null, 60, null, List.of(), clubId));
    }

    private Debate debate(Integer id, DebateVisibility visibility) {
        return Debate.builder()
                .id(id).creatorId(CREATOR_ID).title("Debate")
                .status(DebateStatus.DRAFT).format(DebateFormat.ONE_VS_ONE)
                .visibility(visibility).maxParticipants(2).build();
    }

    private Club club(Integer id) {
        return Club.builder().id(id).title("Club").bannerRef("banner").build();
    }

    private void verifyNoParticipantSave() {
        verify(participantRepository, never()).save(any());
    }
}
