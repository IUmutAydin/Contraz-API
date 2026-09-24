package com.founder.userservice.unit.service.moderation;

import com.founder.userservice.dto.request.moderation.ModerationUserActionRequest;
import com.founder.userservice.dto.response.moderation.ModerationUserActionResponse;
import com.founder.userservice.entity.moderation.ModerationActionDecision;
import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.entity.moderation.ModerationUserAction;
import com.founder.userservice.event.moderation.ModerationUserActionAppliedEvent;
import com.founder.userservice.exception.error.moderation.ModerationException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.service.user.UserService;
import com.founder.userservice.mapper.moderation.ModerationMapper;
import com.founder.userservice.repository.moderation.ModerationReportRepository;
import com.founder.userservice.repository.moderation.ModerationUserActionRepository;
import com.founder.userservice.service.moderation.ModerationUserActionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.founder.userservice.entity.outbox.EventType.MODERATION_USER_ACTION_APPLIED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModerationUserActionServiceTest {

    @Mock
    private ModerationUserActionRepository actionRepository;
    @Mock
    private ModerationReportRepository reportRepository;
    @Mock
    private ModerationMapper moderationMapper;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private UserService userService;
    @InjectMocks
    private ModerationUserActionService actionService;

    @Test
    void apply_temporaryBanSavesActionAndBansUser() {
        var report = report();
        var action = ModerationUserAction.builder()
                .id(21)
                .reportId(10)
                .targetUserId(7)
                .endsAt(java.time.Instant.now().plusSeconds(60))
                .build();
        var response = ModerationUserActionResponse.builder().id(21).build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));
        when(actionRepository.findByReportIdAndDeletedFalse(10)).thenReturn(Optional.empty());
        when(actionRepository.save(any(ModerationUserAction.class))).thenReturn(action);
        when(moderationMapper.toResponse(action)).thenReturn(response);

        var result = actionService.apply(
                10,
                99,
                new ModerationUserActionRequest(
                        ModerationActionDecision.TEMP_BAN, "HARASSMENT", "Ban", 60_000L));

        assertThat(result).isEqualTo(response);
        assertThat(report.getStatus()).isEqualTo(ModerationReportStatus.ACTIONED);
        verify(actionRepository).save(any(ModerationUserAction.class));
        verify(userService).banUser(eq(7), any(java.time.Instant.class));
        verify(outboxHelper).saveOutbox(
                eq("21"), eq("moderation"), eq(MODERATION_USER_ACTION_APPLIED),
                any(ModerationUserActionAppliedEvent.class));
    }

    @Test
    void apply_existingWarningCanBeAppliedAgain() {
        var report = report();
        report.setStatus(ModerationReportStatus.ACTIONED);
        var action = ModerationUserAction.builder()
                .id(21)
                .reportId(10)
                .decision(ModerationActionDecision.WARNING)
                .targetUserId(7)
                .build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));
        when(actionRepository.findByReportIdAndDeletedFalse(10)).thenReturn(Optional.of(action));
        when(actionRepository.save(any(ModerationUserAction.class))).thenReturn(action);
        when(moderationMapper.toResponse(action))
                .thenReturn(ModerationUserActionResponse.builder().id(21).build());

        actionService.apply(
                10, 99, new ModerationUserActionRequest(
                        ModerationActionDecision.WARNING, null, null, -1L));

        verify(actionRepository).save(action);
        verify(outboxHelper).saveOutbox(
                eq("21"), eq("moderation"), eq(MODERATION_USER_ACTION_APPLIED),
                any(ModerationUserActionAppliedEvent.class));
    }

    @Test
    void apply_dismissedReportChangesStatusToActioned() {
        var report = report();
        report.setStatus(ModerationReportStatus.DISMISSED);
        var action = ModerationUserAction.builder().id(21).reportId(10).build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));
        when(actionRepository.findByReportIdAndDeletedFalse(10)).thenReturn(Optional.empty());
        when(actionRepository.save(any(ModerationUserAction.class))).thenReturn(action);
        when(moderationMapper.toResponse(action))
                .thenReturn(ModerationUserActionResponse.builder().id(21).build());

        actionService.apply(
                10, 99, new ModerationUserActionRequest(
                        ModerationActionDecision.WARNING, null, null, 60_000L));

        assertThat(report.getStatus()).isEqualTo(ModerationReportStatus.ACTIONED);
        verify(reportRepository).save(report);
    }

    @Test
    void apply_doesNotDowngradePermanentBanToWarning() {
        var report = report();
        var action = ModerationUserAction.builder()
                .id(21)
                .reportId(10)
                .decision(ModerationActionDecision.PERMANENT_BAN)
                .targetUserId(7)
                .build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));
        when(actionRepository.findByReportIdAndDeletedFalse(10)).thenReturn(Optional.of(action));

        assertThatThrownBy(() -> actionService.apply(
                10, 99, new ModerationUserActionRequest(
                        ModerationActionDecision.WARNING, null, null, null)))
                .isInstanceOf(ModerationException.class);
    }

    private ModerationReport report() {
        return ModerationReport.builder()
                .id(10)
                .reporterUserId(5)
                .targetType(ModerationTargetType.PROFILE)
                .targetId("7")
                .targetUserId(7)
                .reasonCode("HARASSMENT")
                .status(ModerationReportStatus.IN_REVIEW)
                .build();
    }
}
