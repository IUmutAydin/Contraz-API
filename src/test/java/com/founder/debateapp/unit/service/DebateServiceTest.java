package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.*;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.fixture.*;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.service.core.debate.DebateService;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
    @Mock private TagRepository tagRepository;
    @Mock private DebateMapper debateMapper;
    @Mock private EventMapper eventMapper;
    @Mock private OutboxHelper outboxHelper;
    @InjectMocks private DebateService debateService;

    private final User creator = UserFixture.creator();
    private final User stranger = UserFixture.stranger();

    private DebateResponse debateResponse() {
        return new DebateResponse(
                1, "Test Debate", "test-debate-123", "Test topic", "Test description",
                "DRAFT", "FREE", "PUBLIC", "tr", 10, 5,
                null, null, null, 60, null, null,
                List.of(), 1, "Creator", "User", "creator",
                null, null
        );
    }

    @Test
    void create_shouldSaveAndPublish() {
        var request = new DebateCreateRequest(
                "Test Debate", "Test topic", "Test description",
                DebateFormat.FREE_FOR_ALL, DebateVisibility.PUBLIC, "tr",
                10, null, 60, null, null, null, 5
        );
        var debate = DebateFixture.defaultDebate(creator);
        debate.setId(1);

        when(debateMapper.toEntity(any(DebateCreateRequest.class))).thenReturn(debate);
        when(debateRepository.save(any(Debate.class))).thenAnswer(inv -> {
            Debate d = inv.getArgument(0);
            d.setId(1);
            return d;
        });
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(inv -> {
            DebateParticipant p = inv.getArgument(0);
            p.setId(100);
            return p;
        });
        when(debateMapper.toResponse(any(Debate.class))).thenReturn(debateResponse());

        var result = debateService.create(creator, request);

        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(1);
        verify(debateRepository).save(any(Debate.class));
        verify(participantRepository).save(any(DebateParticipant.class));
        verify(outboxHelper, times(2)).publishAndSave(any(AggregateType.class), anyInt(), any(EventType.class), any());
        verify(debateMapper).toResponse(any(Debate.class));
    }

    @Test
    void create_withScheduledAt_shouldSetScheduledStatus() {
        var scheduledTime = Instant.now().plusSeconds(86400);
        var request = new DebateCreateRequest(
                "Scheduled Debate", "Topic", "Desc",
                DebateFormat.FREE_FOR_ALL, DebateVisibility.PUBLIC, "tr",
                10, scheduledTime, 60, null, null, null, 5
        );
        var debate = DebateFixture.defaultDebate(creator);
        debate.setId(1);

        when(debateMapper.toEntity(any(DebateCreateRequest.class))).thenReturn(debate);
        when(debateRepository.save(any(Debate.class))).thenAnswer(inv -> {
            Debate d = inv.getArgument(0);
            d.setId(1);
            return d;
        });
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(inv -> {
            DebateParticipant p = inv.getArgument(0);
            p.setId(100);
            return p;
        });
        when(debateMapper.toResponse(any(Debate.class))).thenReturn(debateResponse());

        debateService.create(creator, request);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.SCHEDULED);
        verify(debateRepository).save(any(Debate.class));
        verify(participantRepository).save(any(DebateParticipant.class));
        verify(outboxHelper, times(2)).publishAndSave(any(AggregateType.class), anyInt(), any(EventType.class), any());
    }

    @Test
    void update_shouldVerifyOwnershipAndUpdate() {
        var request = new DebateUpdateRequest(
                "Updated Title", "Updated Topic", "Updated Desc",
                DebateFormat.FREE_FOR_ALL, DebateVisibility.PUBLIC, "tr",
                10, null, 60, null, null, List.of(), 5
        );
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(debateRepository.save(any(Debate.class))).thenReturn(debate);
        when(debateMapper.toResponse(any(Debate.class))).thenReturn(debateResponse());

        var result = debateService.update(1, creator, request);

        assertThat(result).isNotNull();
        verify(debateMapper).updateFromRequest(request, debate);
        verify(debateRepository).save(debate);
        verify(outboxHelper).publishAndSave(any(), eq(1), any(), any());
    }

    @Test
    void update_whenNotOwner_shouldThrow() {
        var request = new DebateUpdateRequest(
                "Updated Title", "Updated Topic", "Updated Desc",
                DebateFormat.FREE_FOR_ALL, DebateVisibility.PUBLIC, "tr",
                10, null, 60, null, null, List.of(), 5
        );
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> debateService.update(1, stranger, request))
                .isInstanceOf(NotCreatorException.class);
        verify(debateRepository, never()).save(any());
        verify(outboxHelper, never()).publishAndSave(any(AggregateType.class), any(Integer.class), any(EventType.class), any());
    }

    @Test
    void update_whenNotFound_shouldThrow() {
        var request = new DebateUpdateRequest(
                "Title", "Topic", "Desc",
                DebateFormat.FREE_FOR_ALL, DebateVisibility.PUBLIC, "tr",
                10, null, 60, null, null, List.of(), 5
        );

        when(debateRepository.findByIdAndDeletedFalse(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> debateService.update(99, creator, request))
                .isInstanceOf(DebateNotFoundException.class);
    }

    @Test
    void delete_shouldSoftDelete() {
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(debateRepository.save(any(Debate.class))).thenReturn(debate);

        debateService.delete(1, creator);

        assertThat(debate.isDeleted()).isTrue();
        verify(debateRepository).save(debate);
        verify(outboxHelper).publishAndSave(any(), eq(1), any(), any());
    }

    @Test
    void start_fromDraft_shouldSetLive() {
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(debateRepository.save(any(Debate.class))).thenReturn(debate);

        debateService.start(1, creator);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.LIVE);
        assertThat(debate.getStartedAt()).isNotNull();
        verify(debateRepository).save(debate);
        verify(outboxHelper).publishAndSave(any(), eq(1), any(), any());
    }

    @Test
    void start_byModerator_shouldSetLive() {
        var moderator = UserFixture.participant();
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(eq(1), eq(2), anyList()))
                .thenReturn(Optional.of(DebateParticipant.builder()
                        .id(5).debate(debate).user(moderator)
                        .role(ParticipantRole.MODERATOR).status(ParticipantStatus.ACCEPTED).build()));
        when(debateRepository.save(any(Debate.class))).thenReturn(debate);

        debateService.start(1, moderator);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.LIVE);
        verify(debateRepository).save(debate);
    }

    @Test
    void start_byStranger_shouldThrow() {
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(eq(1), eq(4), anyList()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> debateService.start(1, stranger))
                .isInstanceOf(NotCreatorOrModeratorException.class);
        verify(debateRepository, never()).save(any());
    }

    @Test
    void start_fromLive_shouldThrow() {
        var debate = DebateFixture.liveDebate(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> debateService.start(1, creator))
                .isInstanceOf(InvalidDebateStatusException.class);
        verify(debateRepository, never()).save(any());
    }

    @Test
    void end_fromLive_shouldSetCompleted() {
        var debate = DebateFixture.liveDebate(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(debateRepository.save(any(Debate.class))).thenReturn(debate);

        debateService.end(1, creator);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.COMPLETED);
        assertThat(debate.getEndedAt()).isNotNull();
        verify(debateRepository).save(debate);
        verify(outboxHelper).publishAndSave(any(), eq(1), any(), any());
    }

    @Test
    void end_fromDraft_shouldThrow() {
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> debateService.end(1, creator))
                .isInstanceOf(InvalidDebateStatusException.class);
        verify(debateRepository, never()).save(any());
    }

    @Test
    void cancel_fromDraft_shouldSetCancelled() {
        var debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(debateRepository.save(any(Debate.class))).thenReturn(debate);

        debateService.cancel(1, creator);

        assertThat(debate.getStatus()).isEqualTo(DebateStatus.CANCELLED);
        verify(debateRepository).save(debate);
        verify(outboxHelper).publishAndSave(any(), eq(1), any(), any());
    }

    @Test
    void cancel_fromCompleted_shouldThrow() {
        var debate = DebateFixture.completedDebate(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> debateService.cancel(1, creator))
                .isInstanceOf(InvalidDebateStatusException.class);
        verify(debateRepository, never()).save(any());
    }
}
