package com.founder.debateservice.unit.service;

import com.founder.debateservice.dto.request.debate.DebateCreateRequest;
import com.founder.debateservice.dto.request.debate.DebatePatchRequest;
import com.founder.debateservice.dto.request.debate.DebateUpdateRequest;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;
import com.founder.debateservice.entity.debate.*;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.exception.error.club.*;
import com.founder.debateservice.exception.error.debate.*;
import com.founder.debateservice.exception.error.tag.TagException;
import com.founder.debateservice.exception.error.vote.VoteException;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.debate.TagRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.debate.DebateService;
import com.founder.debateservice.service.core.vote.VoteService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateServiceTest {

    @Mock private DebateRepository debateRepository;
    @Mock private DebateParticipantRepository participantRepository;
    @Mock private DebateOutcomeRepository outcomeRepository;
    @Mock private TagRepository tagRepository;
    @Mock private DebateMapper debateMapper;
    @Mock private EventMapper eventMapper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private DebateServiceHelper helper;
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private VoteService voteService;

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
        when(tagRepository.findByNameIgnoreCaseIn(List.of("tag1"))).thenReturn(List.of(
                Tag.builder().id(1).name("tag1").usageCount(5).build()));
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

        verify(outboxHelper, times(1)).saveOutbox(anyString(), eq("debate"), any(EventType.class), any());
    }

    @Test
    void create_oneVsOne_shouldForceMaxDebatersTo2() {
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 200, 20, null, 60, null, List.of("tag1"), null));
        var debate = Debate.builder().format(DebateFormat.ONE_VS_ONE).maxParticipants(200).maxDebaters(20).build();
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        when(tagRepository.findByNameIgnoreCaseIn(List.of("tag1"))).thenReturn(List.of(
                Tag.builder().id(1).name("tag1").usageCount(5).build()));
        setupCreateMocks();

        debateService.create(42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(2);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(200);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isNotEqualTo(2);
    }

    @Test
    void create_oneVsOne_withoutExplicitLimits_shouldDefaultParticipantsAndForceDebaters() {
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", null, null, null, 60, null, List.of("tag1"), null));
        var debate = Debate.builder().format(DebateFormat.ONE_VS_ONE).build();
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        when(tagRepository.findByNameIgnoreCaseIn(List.of("tag1"))).thenReturn(List.of(
                Tag.builder().id(1).name("tag1").usageCount(5).build()));
        setupCreateMocks();

        debateService.create(42, request);

        assertThat(request.settings().maxParticipants()).isEqualTo(200);
        assertThat(request.settings().maxDebaters()).isEqualTo(20);
        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(200);
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(2);
    }

    @Test
    void create_teamFormat_shouldKeepProvidedMaxParticipants() {
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test", "desc", DebateFormat.TEAM,
                DebateVisibility.PUBLIC, "tr", 6, 20, null, 60, null, List.of(), null));
        var debate = Debate.builder().format(DebateFormat.TEAM).maxParticipants(6).maxDebaters(20).build();
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();

        debateService.create(42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(6);
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(20);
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
                DebateVisibility.PUBLIC, "en", null, 30, null, List.of()));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Updated").status("DRAFT")
                        .format("TEAM").visibility("PUBLIC").language("en")
                        .maxParticipants(4).durationMinutes(30).description("desc2")
                        .tags(List.of()).build());

        debateService.update(1, 42, request);

        verify(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), eq(debate));
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_UPDATED), any());
    }

    @Test
    void update_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(DEBATE_STATE_INVALID))
                .when(helper).checkUpdatableStatus(debate);

        assertThatThrownBy(() -> debateService.update(1, 42, mock(DebateUpdateRequest.class)))
                .isInstanceOf(DebateException.class);

        verify(debateRepository, never()).save(any());
    }

    @Test
    void update_completedDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.COMPLETED);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(DEBATE_STATE_INVALID))
                .when(helper).checkUpdatableStatus(debate);

        assertThatThrownBy(() -> debateService.update(1, 42, mock(DebateUpdateRequest.class)))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void update_notOwner_shouldThrowNotCreator() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(CREATOR_PERMISSION_REQUIRED)).when(helper).checkOwnership(debate, 99);

        assertThatThrownBy(() -> debateService.update(1, 99, mock(DebateUpdateRequest.class)))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void update_toOneVsOne_withoutDebaters_resetsMaxDebatersTo2() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(6).maxDebaters(20).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Title", null, DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", null, 60, null, List.of()));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.ONE_VS_ONE);
            return null;
        }).when(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), any(Debate.class));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Title").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(6).durationMinutes(60).build());

        debateService.update(1, 42, request);

        verify(participantRepository).countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER);
        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getFormat()).isEqualTo(DebateFormat.ONE_VS_ONE);
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(2);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(6);
    }

    @Test
    void update_toOneVsOne_withTwoDebaters_setsMaxDebatersTo2() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(6).maxDebaters(20).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Title", null, DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", null, 60, null, List.of()));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.ONE_VS_ONE);
            return null;
        }).when(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), any(Debate.class));
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(2L);
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Title").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(6).durationMinutes(60).build());

        debateService.update(1, 42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getFormat()).isEqualTo(DebateFormat.ONE_VS_ONE);
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(2);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(6);
    }

    @Test
    void update_toOneVsOne_withThreeDebaters_throwsCapacityReachedAndSkipsUpdate() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(6).maxDebaters(20).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Title", null, DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", null, 60, null, List.of()));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.ONE_VS_ONE);
            return null;
        }).when(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), any(Debate.class));
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(3L);

        assertThatThrownBy(() -> debateService.update(1, 42, request))
                .isInstanceOfSatisfying(DebateException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(DEBATE_DEBATER_CAPACITY_REACHED));

        verify(debateRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(eq("1"), anyString(), any(), any());
        assertThat(debate.getMaxDebaters()).isEqualTo(20);
        assertThat(debate.getMaxParticipants()).isEqualTo(6);
    }

    @Test
    void update_fromOneVsOneToTeam_resetsMaxDebatersToDefault() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.ONE_VS_ONE).maxParticipants(6).maxDebaters(2).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Title", null, DebateFormat.TEAM,
                DebateVisibility.PUBLIC, "tr", null, 60, null, List.of()));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.TEAM);
            return null;
        }).when(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), any(Debate.class));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Title").status("DRAFT")
                        .format("TEAM").visibility("PUBLIC").language("tr")
                        .maxParticipants(6).durationMinutes(60).build());

        debateService.update(1, 42, request);

        verify(participantRepository, never()).countAcceptedByDebateIdAndSideNot(anyInt(), any());
        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getFormat()).isEqualTo(DebateFormat.TEAM);
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(20);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(6);
    }

    @Test
    void update_sameFormat_keepsMaxDebatersAndParticipants() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(6).maxDebaters(12).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebateUpdateRequest(new DebateUpdateRequest.Settings(
                "Title", null, DebateFormat.TEAM,
                DebateVisibility.PUBLIC, "tr", null, 60, null, List.of()));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.TEAM);
            return null;
        }).when(debateMapper).updateFromRequest(any(DebateUpdateRequest.Settings.class), any(Debate.class));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Title").status("DRAFT")
                        .format("TEAM").visibility("PUBLIC").language("tr")
                        .maxParticipants(6).durationMinutes(60).build());

        debateService.update(1, 42, request);

        verify(participantRepository, never()).countAcceptedByDebateIdAndSideNot(anyInt(), any());
        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(12);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(6);
    }

    @Test
    void patch_draftDebate_shouldUpdateAndPublish() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebatePatchRequest(new DebatePatchRequest.Settings("Patched", null, null, null, null, null, null, null, null));
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Patched").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(2).durationMinutes(60).description("desc")
                        .tags(List.of()).build());

        debateService.patch(1, 42, request);

        verify(debateMapper).patchFromRequest(any(DebatePatchRequest.Settings.class), eq(debate));
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_UPDATED), any());
    }

    @Test
    void patch_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(DEBATE_STATE_INVALID))
                .when(helper).checkUpdatableStatus(debate);

        assertThatThrownBy(() -> debateService.patch(1, 42, mock(DebatePatchRequest.class)))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void patch_toOneVsOne_withoutDebaters_resetsMaxDebatersTo2() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(8).maxDebaters(12).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebatePatchRequest(new DebatePatchRequest.Settings(null, null, DebateFormat.ONE_VS_ONE, null, null, null, null, null, null));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.ONE_VS_ONE);
            return null;
        }).when(debateMapper).patchFromRequest(any(DebatePatchRequest.Settings.class), any(Debate.class));
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(0L);
        when(debateMapper.toResponse(any())).thenReturn(
                DebateDetailResponse.builder().id(1).title("Title").status("DRAFT")
                        .format("ONE_VS_ONE").visibility("PUBLIC").language("tr")
                        .maxParticipants(8).durationMinutes(60).build());

        debateService.patch(1, 42, request);

        var debateCaptor = ArgumentCaptor.forClass(Debate.class);
        verify(debateRepository).save(debateCaptor.capture());
        assertThat(debateCaptor.getValue().getFormat()).isEqualTo(DebateFormat.ONE_VS_ONE);
        assertThat(debateCaptor.getValue().getMaxDebaters()).isEqualTo(2);
        assertThat(debateCaptor.getValue().getMaxParticipants()).isEqualTo(8);
    }

    @Test
    void patch_toOneVsOne_withThreeDebaters_throwsCapacityReachedAndSkipsUpdate() {
        var debate = Debate.builder().id(1).creatorId(42).status(DebateStatus.DRAFT)
                .format(DebateFormat.TEAM).maxParticipants(8).maxDebaters(12).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        var request = new DebatePatchRequest(new DebatePatchRequest.Settings(null, null, DebateFormat.ONE_VS_ONE, null, null, null, null, null, null));
        doAnswer(inv -> {
            var d = inv.getArgument(1, Debate.class);
            d.setFormat(DebateFormat.ONE_VS_ONE);
            return null;
        }).when(debateMapper).patchFromRequest(any(DebatePatchRequest.Settings.class), any(Debate.class));
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(3L);

        assertThatThrownBy(() -> debateService.patch(1, 42, request))
                .isInstanceOfSatisfying(DebateException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(DEBATE_DEBATER_CAPACITY_REACHED));

        verify(debateRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(eq("1"), anyString(), any(), any());
        assertThat(debate.getMaxDebaters()).isEqualTo(12);
        assertThat(debate.getMaxParticipants()).isEqualTo(8);
    }

    @Test
    void delete_draftDebate_shouldSoftDelete() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.delete(1, 42);

        assertThat(debate.isDeleted()).isTrue();
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_DELETED), any());
    }

    @Test
    void delete_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThatThrownBy(() -> debateService.delete(1, 42))
                .isInstanceOf(DebateException.class);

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
    void deleteByAdmin_liveDebate_shouldSoftDelete() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(debateRepository.findById(1)).thenReturn(Optional.of(debate));

        debateService.deleteByAdmin(1);

        assertThat(debate.isDeleted()).isTrue();
        verify(debateRepository).save(debate);
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_DELETED), any());
    }

    @Test
    void restore_deletedDebate_shouldMakeItVisibleAgain() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        debate.setDeleted(true);
        when(debateRepository.findById(1)).thenReturn(Optional.of(debate));

        debateService.restore(1);

        assertThat(debate.isDeleted()).isFalse();
        verify(debateRepository).save(debate);
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_UPDATED), any());
    }

    @Test
    void start_draftDebate_shouldSetLive() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.startIfValid(eq(1), any())).thenReturn(1);

        debateService.start(1, 42);

        verify(debateRepository).startIfValid(eq(1), any());
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_STARTED), any());
    }

    @Test
    void start_scheduledDebate_shouldSetLive() {
        var debate = buildDebate(1, 42, DebateStatus.SCHEDULED);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.startIfValid(eq(1), any())).thenReturn(1);

        debateService.start(1, 42);

        verify(debateRepository).startIfValid(eq(1), any());
    }

    @Test
    void start_moderatorCanStart_shouldSetLive() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.startIfValid(eq(1), any())).thenReturn(1);

        debateService.start(1, 99);

        verify(debateRepository).startIfValid(eq(1), any());
    }

    @Test
    void start_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.startIfValid(eq(1), any())).thenReturn(0);

        assertThatThrownBy(() -> debateService.start(1, 42))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void start_notCreatorOrModerator_shouldThrow() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(MANAGEMENT_PERMISSION_REQUIRED)).when(helper).checkCreatorOrModerator(debate, 99);

        assertThatThrownBy(() -> debateService.start(1, 99))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void end_withExistingOutcome_shouldNotCreateNew() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.endIfValid(eq(1), any())).thenReturn(1);
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(DebateOutcome.builder().id(1).build()));

        debateService.end(1, 42);

        verify(outcomeRepository, never()).save(any());
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_COMPLETED), any());
        verifyNoInteractions(voteService);
    }

    @Test
    void end_withOpenVote_shouldCloseVoteThenComplete() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        debate.setVoteStatus(VoteStatus.OPEN);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.endIfValid(eq(1), any())).thenReturn(1);
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(DebateOutcome.builder()
                .id(1)
                .resultType(ResultType.WINNER)
                .forVotes(2)
                .againstVotes(1)
                .totalVotesCast(3)
                .build()));

        debateService.end(1, 42);

        var inOrder = inOrder(voteService, debateRepository, outboxHelper);
        inOrder.verify(voteService).closeVote(1, 42);
        inOrder.verify(debateRepository).endIfValid(eq(1), any(Instant.class));
        inOrder.verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(EventType.DEBATE_COMPLETED), any());
        verify(outcomeRepository, never()).save(any());
    }

    @Test
    void end_withOpenVote_closeVoteThrows_shouldPropagate() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        debate.setVoteStatus(VoteStatus.OPEN);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new VoteException(VOTING_STATE_INVALID)).when(voteService).closeVote(1, 42);

        assertThatThrownBy(() -> debateService.end(1, 42))
                .isInstanceOf(VoteException.class);

        verify(debateRepository, never()).endIfValid(anyInt(), any());
        verify(outcomeRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }

    @Test
    void end_withoutOutcome_shouldCreateNoContest() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.endIfValid(eq(1), any())).thenReturn(1);
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.empty());
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        debateService.end(1, 42);

        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.NO_CONTEST);
        assertThat(outcomeCaptor.getValue().getTotalVotesCast()).isEqualTo(0);
        verifyNoInteractions(voteService);
    }

    @Test
    void end_notLiveDebate_shouldThrow() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.endIfValid(eq(1), any())).thenReturn(0);

        assertThatThrownBy(() -> debateService.end(1, 42))
                .isInstanceOf(DebateException.class);
        verify(outcomeRepository, never()).save(any());
        verifyNoInteractions(voteService);
    }

    @Test
    void cancel_scheduledDebate_shouldCancelViaConditionalUpdate() {
        var debate = buildDebate(1, 42, DebateStatus.SCHEDULED);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.cancelIfValid(eq(1), eq(DebateStatus.SCHEDULED), any(Instant.class))).thenReturn(1);
        when(eventMapper.toDebateCancelledEvent(any(Debate.class), anyList()))
                .thenReturn(mock(com.founder.debateservice.event.debate.DebateCancelledEvent.class));

        debateService.cancel(1, 42);

        verify(debateRepository).cancelIfValid(eq(1), eq(DebateStatus.SCHEDULED), any(Instant.class));
        verify(debateRepository, never()).save(any());
        verify(outcomeRepository, never()).save(any());
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_CANCELLED), any());
    }

    @Test
    void cancel_concurrentStateChange_shouldThrowInvalidState() {
        var debate = buildDebate(1, 42, DebateStatus.SCHEDULED);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.cancelIfValid(eq(1), eq(DebateStatus.SCHEDULED), any(Instant.class))).thenReturn(0);

        assertThatThrownBy(() -> debateService.cancel(1, 42))
                .isInstanceOf(DebateException.class)
                .hasMessage("Invalid debate state for this operation");

        verify(debateRepository, never()).save(any());
        verify(outcomeRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(eq("1"), eq("debate"), any(), any());
    }

    @Test
    void cancel_liveDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThatThrownBy(() -> debateService.cancel(1, 42))
                .isInstanceOf(DebateException.class)
                .hasMessage("Invalid debate state for this operation");

        verify(debateRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), eq("debate"), any(), any());
    }

    @Test
    void cancel_completedDebate_shouldThrow() {
        var debate = buildDebate(1, 42, DebateStatus.COMPLETED);
        when(helper.findActiveById(1)).thenReturn(debate);

        assertThatThrownBy(() -> debateService.cancel(1, 42))
                .isInstanceOf(DebateException.class);
        verify(outcomeRepository, never()).save(any());
    }

    @Test
    void create_withExistingTags_shouldNotCreateNew() {
        var request = buildCreateRequest();
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();
        when(tagRepository.findByNameIgnoreCaseIn(List.of("tag1"))).thenReturn(List.of(
                Tag.builder().id(1).name("tag1").usageCount(5).build()));

        debateService.create(42, request);

        verify(tagRepository, never()).save(any());
    }

    @Test
    void create_withUnknownTag_shouldThrowTagNotFound() {
        var request = buildCreateRequest();
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        when(tagRepository.findByNameIgnoreCaseIn(List.of("tag1"))).thenReturn(List.of());

        assertThatThrownBy(() -> debateService.create(42, request))
                .isInstanceOf(TagException.class);
    }

    @Test
    void deplete_liveDebate_shouldDepleteAndSaveOutcome() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(debateRepository.depleteIfValid(eq(1), any())).thenReturn(1);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.empty());
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        debateService.deplete(1);

        verify(debateRepository).depleteIfValid(eq(1), any());
        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.NO_CONTEST);
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_DEPLETED), any());
    }

    @Test
    void deplete_liveDebate_existingOutcome_shouldSkipOutcomeSave() {
        var debate = buildDebate(1, 42, DebateStatus.LIVE);
        when(debateRepository.depleteIfValid(eq(1), any())).thenReturn(1);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(DebateOutcome.builder().id(1).build()));

        debateService.deplete(1);

        verify(outcomeRepository, never()).save(any());
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"), eq(EventType.DEBATE_DEPLETED), any());
    }

    @Test
    void deplete_invalidStatus_shouldReturnEarly() {
        when(debateRepository.depleteIfValid(eq(1), any())).thenReturn(0);

        debateService.deplete(1);

        verify(debateRepository).depleteIfValid(eq(1), any());
        verify(outcomeRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), eq("debate"), any(), any());
    }

    @Test
    void deplete_debateNotFoundAfterUpdate_shouldThrowAndSkipOutbox() {
        when(debateRepository.depleteIfValid(eq(1), any())).thenReturn(1);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> debateService.deplete(1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Debate not found after depletion");

        verify(outcomeRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), eq("debate"),
                eq(EventType.DEBATE_DEPLETED), any());
    }

    @Test
    void create_withTags_shouldIncrementUsageCount() {
        var tag = Tag.builder().id(1).name("tag1").usageCount(5).build();
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test Debate", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 2, null, 60, null, List.of("tag1")));
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();
        when(tagRepository.findByNameIgnoreCaseIn(List.of("tag1"))).thenReturn(List.of(tag));

        debateService.create(42, request);

        assertThat(tag.getUsageCount()).isEqualTo(6);
        verify(tagRepository).saveAll(Set.of(tag));
    }

    @Test
    void create_withMultipleTags_shouldIncrementEachUsageCount() {
        var tag1 = Tag.builder().id(1).name("tech").usageCount(3).build();
        var tag2 = Tag.builder().id(2).name("ai").usageCount(7).build();
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test Debate", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 2, null, 60, null, List.of("tech", "ai")));
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();
        when(tagRepository.findByNameIgnoreCaseIn(List.of("tech", "ai"))).thenReturn(List.of(tag1, tag2));

        debateService.create(42, request);

        assertThat(tag1.getUsageCount()).isEqualTo(4);
        assertThat(tag2.getUsageCount()).isEqualTo(8);
        verify(tagRepository).saveAll(Set.of(tag1, tag2));
    }

    @Test
    void create_withoutTags_shouldNotIncrementUsageCount() {
        var request = new DebateCreateRequest(new DebateCreateRequest.Settings(
                "Test Debate", "desc", DebateFormat.ONE_VS_ONE,
                DebateVisibility.PUBLIC, "tr", 2, null, 60, null, List.of()));
        var debate = buildDebate(null, null, DebateStatus.DRAFT);
        when(debateMapper.toEntity(any(DebateCreateRequest.Settings.class))).thenReturn(debate);
        setupCreateMocks();

        debateService.create(42, request);

        verify(tagRepository, never()).saveAll(any());
    }

    @Test
    void delete_withTags_shouldDecrementUsageCount() {
        var tag = Tag.builder().id(1).name("tag1").usageCount(5).build();
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        debate.setTags(Set.of(tag));
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.delete(1, 42);

        assertThat(tag.getUsageCount()).isEqualTo(4);
        verify(tagRepository).saveAll(Set.of(tag));
    }

    @Test
    void delete_withZeroUsageCount_shouldNotGoBelowZero() {
        var tag = Tag.builder().id(1).name("tag1").usageCount(0).build();
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        debate.setTags(Set.of(tag));
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.delete(1, 42);

        assertThat(tag.getUsageCount()).isEqualTo(0);
        verify(tagRepository).saveAll(Set.of(tag));
    }

    @Test
    void delete_withoutTags_shouldNotDecrementUsageCount() {
        var debate = buildDebate(1, 42, DebateStatus.DRAFT);
        when(helper.findActiveById(1)).thenReturn(debate);

        debateService.delete(1, 42);

        verify(tagRepository, never()).saveAll(any());
    }
}
