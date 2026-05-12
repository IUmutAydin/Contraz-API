package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.service.core.debate.DebateService;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateServiceTest {

    @Mock private DebateRepository debateRepository;
    @Mock private DebateParticipantRepository participantRepository;
    @Mock private DebateOutcomeRepository outcomeRepository;
    @Mock private VoteRepository voteRepository;
    @Mock private TagRepository tagRepository;
    @Mock private DebateMapper debateMapper;
    @Mock private EventMapper eventMapper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private DebateServiceHelper helper;

    @InjectMocks private DebateService debateService;

    private Debate buildDebate(Integer id, Integer creatorId, DebateStatus status) {
        return Debate.builder()
                .id(id).creatorId(creatorId).title("Test Debate")
                .status(status).format(DebateFormat.ONE_VS_ONE)
                .visibility(DebateVisibility.PUBLIC).maxParticipants(2).build();
    }

    private DebateCreateRequest buildCreateRequest() {
        return new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test Debate", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 2, null, 60, null, List.of("tag1")));
    }

    private void setupCreateMocks() {
        when(debateRepository.save(any(Debate.class))).thenAnswer(inv -> {
            var d = inv.getArgument(0, Debate.class);
            ReflectionTestUtils.setField(d, "id", 1);
            return d;
        });
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(inv -> {
            var p = inv.getArgument(0, DebateParticipant.class);
            ReflectionTestUtils.setField(p, "id", 10);
            return p;
        });
        when(debateMapper.toResponse(any(Debate.class))).thenReturn(
                DebateDetailResponse.builder()
                        .id(1).title("Test Debate").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(2).durationMinutes(60).description("desc")
                        .tags(List.of()).build());
    }

    @Test
    void create_validRequest_shouldSaveDebateAndCreatorParticipant() {
        var request = buildCreateRequest();
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();

        var result = debateService.create(42, request);

        assertThat(result).isNotNull();

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getCreatorId()).isEqualTo(42);
        assertThat(debateCaptor.getValue().getStatus()).isEqualTo(DebateStatus.DRAFT);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(2);

        var participantCaptor = ArgumentCaptor.forClass(DebateParticipant.class);
        verify(participantRepository).save(participantCaptor.capture());
        assertThat(participantCaptor.getValue().getUserId()).isEqualTo(42);
        assertThat(participantCaptor.getValue().getRole()).isEqualTo(ParticipantRole.CREATOR);
        assertThat(participantCaptor.getValue().getStatus()).isEqualTo(ParticipantStatus.ACCEPTED);
        assertThat(participantCaptor.getValue().getSide()).isEqualTo(ParticipantSide.OBSERVER);

        verify(outboxHelper, times(1)).publishAndSave(
                any(AggregateType.class), anyInt(), any(EventType.class), any());
    }

    @Test
    void create_oneVsOne_shouldForceMaxParticipantsTo2() {
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 10, null, 60, null, List.of("tag1")));
        var debate = Debate.builder().format(DebateFormat.ONE_VS_ONE).maxParticipants(10).build();
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();

        debateService.create(42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(2);
    }

    @Test
    void create_teamFormat_shouldKeepProvidedMaxParticipants() {
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test", "desc", DebateFormat.TEAM,
                DebateVisibility.PUBLIC, "tr", 6, null, 60, null, List.of()));
        var debate = Debate.builder().format(DebateFormat.TEAM).maxParticipants(6).build();
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();

        debateService.create(42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(6);
    }

    @Test
    void create_withScheduledAt_shouldSetScheduledStatus() {
        var scheduledTime = Instant.now().plusSeconds(3600);
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Scheduled", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 2, scheduledTime, 60, null, null));
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();

        debateService.create(42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getStatus()).isEqualTo(DebateStatus.SCHEDULED);
    }

    @Test
    void update_draftDebate_ownerUpdate_shouldSaveAndPublish() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Updated", "desc2", DebateFormat.TEAM,
                DebateVisibility.PUBLIC, "en", 4, null, 30, null, List.of()));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Updated").status("DRAFT")
                        .format("TEAM").visibility("PUBLIC").language("en")
                        .maxParticipants(4).durationMinutes(30).description("desc2")
                        .tags(List.of()).build());

        debateService.update(1, 42, request);

        verify(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), eq(debate));
        verify(outboxHelper).publishAndSave(eq(AggregateType.DEBATE), eq(1), eq(EventType.DEBATE_UPDATED), any());
    }

    @Test
    void update_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new InvalidDebateStatusException("Debate can only be updated in DRAFT or SCHEDULED status"))
                .when(helper).checkUpdatableStatus(debate);

        assertThatThrownBy(() -> debateService.update(1, 42, mock(DebateUpdateRequest.class)))
                .isInstanceOf(InvalidDebateStatusException.class);

        verify(debateRepository, never()).save(any());
    }

    @Test
    void update_completedDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.COMPLETED);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new InvalidDebateStatusException("Debate can only be updated in DRAFT or SCHEDULED status"))
                .when(helper).checkUpdatableStatus(debate);

        assertThatThrownBy(() -> debateService.update(1, 42, mock(DebateUpdateRequest.class)))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void update_notOwner_shouldThrowNotCreator() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new NotCreatorException()).when(helper).checkOwnership(debate, 99);

        assertThatThrownBy(() -> debateService.update(1, 99, mock(DebateUpdateRequest.class)))
                .isInstanceOf(NotCreatorException.class);
    }

    @Test
    void update_toOneVsOne_shouldForceMaxParticipantsTo2() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(6).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Title", null, DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 6, null, 60, null, List.of()));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.ONE_VS_ONE);
            d.setMaxParticipants(6);
            return null;
        }).when(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), any(Debate.class));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Title").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(2).durationMinutes(60).build());

        debateService.update(1, 42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(2);
    }

    @Test
    void patch_draftDebate_shouldUpdateAndPublish() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebatePatchRequest(new DebatePatchRequest.Settings("Patched", null, null, null, null, null, null, null, null, null));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Patched").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(2).durationMinutes(60).description("desc")
                        .tags(List.of()).build());

        debateService.patch(1, 42, request);

        verify(debateMapper).patchFromRequest(any(DebatePatchRequest.Settings.class), eq(debate));
        verify(outboxHelper).publishAndSave(eq(AggregateType.DEBATE), eq(1), eq(EventType.DEBATE_UPDATED), any());
    }

    @Test
    void patch_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new InvalidDebateStatusException("Debate can only be updated in DRAFT or SCHEDULED status"))
                .when(helper).checkUpdatableStatus(debate);

        assertThatThrownBy(() -> debateService.patch(1, 42, mock(DebatePatchRequest.class)))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void patch_toOneVsOne_shouldForceMaxParticipantsTo2() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(8).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebatePatchRequest(new DebatePatchRequest.Settings(null, null, DebateFormat.ONE_VS_ONE, null, null, null, null, null, null, null));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.ONE_VS_ONE);
            d.setMaxParticipants(8);
            return null;
        }).when(debateMapper).patchFromRequest(any(DebatePatchRequest.Settings.class), any(Debate.class));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Title").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(2).durationMinutes(60).build());

        debateService.patch(1, 42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(2);
    }

    @Test
    void delete_draftDebate_shouldSoftDelete() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.delete(1, 42);

        assertThat(debate.isDeleted()).isTrue();
        verify(outboxHelper).publishAndSave(eq(AggregateType.DEBATE), eq(1), eq(EventType.DEBATE_DELETED), any());
    }

    @Test
    void delete_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThatThrownBy(() -> debateService.delete(1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);

        verify(debateRepository, never()).save(any());
    }

    @Test
    void delete_cancelledDebate_shouldSucceed() {
        var debate = buildDebate(1, 42, DebateStatus.CANCELLED);
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.delete(1, 42);

        assertThat(debate.isDeleted()).isTrue();
    }

    @Test
    void start_draftDebate_shouldSetLive() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.start(1, 42);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.LIVE);
        assertThat(debate.getStartedAt()).isNotNull();
    }

    @Test
    void start_scheduledDebate_shouldSetLive() {
        var debate = buildDebate(1, 42, DebateStatus.SCHEDULED);
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.start(1, 42);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.LIVE);
    }

    @Test
    void start_moderatorCanStart_shouldSetLive() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.start(1, 99);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.LIVE);
    }

    @Test
    void start_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThatThrownBy(() -> debateService.start(1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void start_notCreatorOrModerator_shouldThrow() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new NotCreatorOrModeratorException()).when(helper).checkCreatorOrModerator(debate, 99);

        assertThatThrownBy(() -> debateService.start(1, 99))
                .isInstanceOf(NotCreatorOrModeratorException.class);
    }

    @Test
    void end_liveDebate_forVotesWin_shouldCreateWinnerOutcome() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(7L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(3L);
        when(outcomeRepository.save(any())).thenAnswer(inv -> {
            var o = inv.getArgument(0, DebateOutcome.class);
            ReflectionTestUtils.setField(o, "id", 1);
            return o;
        });

        debateService.end(1, 42);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.COMPLETED);
        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getWinningSide()).isEqualTo(ParticipantSide.FOR);
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.WINNER);
        assertThat(outcomeCaptor.getValue().getForVotes()).isEqualTo(7);
        assertThat(outcomeCaptor.getValue().getAgainstVotes()).isEqualTo(3);
        assertThat(outcomeCaptor.getValue().getTotalVotesCast()).isEqualTo(10);
    }

    @Test
    void end_liveDebate_againstVotesWin_shouldCreateWinnerOutcome() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(2L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(5L);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        debateService.end(1, 42);

        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getWinningSide()).isEqualTo(ParticipantSide.AGAINST);
    }

    @Test
    void end_liveDebate_draw_shouldCreateDrawOutcome() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(5L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(5L);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        debateService.end(1, 42);

        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getWinningSide()).isNull();
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.DRAW);
    }

    @Test
    void end_liveDebate_noVotes_shouldCreateNoContestOutcome() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(0L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(0L);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        debateService.end(1, 42);

        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.NO_CONTEST);
    }

    @Test
    void end_notLiveDebate_shouldThrow() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThatThrownBy(() -> debateService.end(1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);
        verify(outcomeRepository, never()).save(any());
    }

    @Test
    void cancel_liveDebate_shouldCreateCancelledOutcome() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(eventMapper.toDebateCancelledEvent(any())).thenReturn(mock(com.founder.debateapp.event.sync.DebateCancelledEvent.class));

        debateService.cancel(1, 42);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.CANCELLED);
        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.CANCELLED);
    }

    @Test
    void cancel_completedDebate_shouldThrow() {
        var debate = buildDebate(1, 42, DebateStatus.COMPLETED);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThatThrownBy(() -> debateService.cancel(1, 42))
                .isInstanceOf(InvalidDebateStatusException.class);
        verify(outcomeRepository, never()).save(any());
    }

    @Test
    void findActiveById_existing_shouldReturn() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThat(debateService.findActiveById(1)).isEqualTo(debate);
    }

    @Test
    void findActiveById_notFound_shouldThrow() {
        when(helper.findActiveById(1)).thenThrow(new DebateNotFoundException());

        assertThatThrownBy(() -> debateService.findActiveById(1))
                .isInstanceOf(DebateNotFoundException.class);
    }

    @Test
    void create_withExistingTags_shouldNotCreateNew() {
        var request = buildCreateRequest();
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();
        when(tagRepository.findByNameIgnoreCase("tag1")).thenReturn(Optional.of(
                Tag.builder().id(1).name("tag1").usageCount(5).build()));

        debateService.create(42, request);

        verify(tagRepository, never()).save(any());
    }

    @Test
    void create_withNewTag_shouldCreateTag() {
        var request = buildCreateRequest();
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();
        when(tagRepository.findByNameIgnoreCase("tag1")).thenReturn(Optional.empty());
        when(tagRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        debateService.create(42, request);

        verify(tagRepository).save(any(Tag.class));
    }
}
