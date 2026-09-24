package com.founder.userservice.unit.service.moderation;

import com.founder.userservice.dto.request.moderation.ModerationContentActionRequest;
import com.founder.userservice.dto.response.moderation.ModerationContentActionResponse;
import com.founder.userservice.entity.moderation.ModerationContentAction;
import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.event.moderation.DebateContentRemovalRequestedEvent;
import com.founder.userservice.event.moderation.ProfilePictureRemovalRequestedEvent;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.moderation.ModerationMapper;
import com.founder.userservice.repository.moderation.ModerationContentActionRepository;
import com.founder.userservice.repository.moderation.ModerationReportRepository;
import com.founder.userservice.service.club.ClubService;
import com.founder.userservice.service.moderation.ModerationContentActionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.founder.userservice.entity.outbox.EventType.MODERATION_DEBATE_CONTENT_REMOVAL_REQUESTED;
import static com.founder.userservice.entity.outbox.EventType.MODERATION_PROFILE_PICTURE_REMOVAL_REQUESTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModerationContentActionServiceTest {

    @Mock
    private ModerationContentActionRepository actionRepository;
    @Mock
    private ModerationReportRepository reportRepository;
    @Mock
    private ModerationMapper moderationMapper;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private ClubService clubService;
    @InjectMocks
    private ModerationContentActionService actionService;

    @Test
    void apply_savesActionAndRequestsProfilePictureRemoval() {
        var report = report(ModerationTargetType.PROFILE_PICTURE, "42");
        var action = ModerationContentAction.builder().id(20).reportId(10).build();
        var response = ModerationContentActionResponse.builder().id(20).build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));
        when(actionRepository.findByReportIdAndDeletedFalse(10)).thenReturn(Optional.empty());
        when(actionRepository.save(any(ModerationContentAction.class))).thenReturn(action);
        when(moderationMapper.toResponse(action)).thenReturn(response);

        var result = actionService.apply(
                10, 99, new ModerationContentActionRequest("HARASSMENT", "Remove"));

        assertThat(result).isEqualTo(response);
        assertThat(report.getStatus()).isEqualTo(ModerationReportStatus.ACTIONED);
        verify(actionRepository).save(any(ModerationContentAction.class));
        verify(reportRepository).save(report);
        verify(outboxHelper).saveOutbox(
                eq("42"), eq("moderation.file"), eq(MODERATION_PROFILE_PICTURE_REMOVAL_REQUESTED),
                any(ProfilePictureRemovalRequestedEvent.class));
    }

    @Test
    void apply_dismissedReportIsActioned() {
        var report = report(ModerationTargetType.DEBATE, "42");
        report.setStatus(ModerationReportStatus.DISMISSED);
        var action = ModerationContentAction.builder().id(20).reportId(10).build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));
        when(actionRepository.findByReportIdAndDeletedFalse(10)).thenReturn(Optional.empty());
        when(actionRepository.save(any(ModerationContentAction.class))).thenReturn(action);
        when(moderationMapper.toResponse(action))
                .thenReturn(ModerationContentActionResponse.builder().id(20).build());

        actionService.apply(10, 99, new ModerationContentActionRequest(null, null));

        assertThat(report.getStatus()).isEqualTo(ModerationReportStatus.ACTIONED);
        verify(reportRepository).save(report);
        verify(outboxHelper).saveOutbox(
                eq("42"), eq("moderation.debate"), eq(MODERATION_DEBATE_CONTENT_REMOVAL_REQUESTED),
                any(DebateContentRemovalRequestedEvent.class));
    }

    @Test
    void apply_existingActionIsIdempotent() {
        var report = report(ModerationTargetType.DEBATE, "42");
        report.setStatus(ModerationReportStatus.ACTIONED);
        var action = ModerationContentAction.builder().id(20).reportId(10).build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));
        when(actionRepository.findByReportIdAndDeletedFalse(10)).thenReturn(Optional.of(action));
        when(moderationMapper.toResponse(action))
                .thenReturn(ModerationContentActionResponse.builder().id(20).build());

        actionService.apply(10, 99, new ModerationContentActionRequest(null, null));

        verify(actionRepository, never()).save(any(ModerationContentAction.class));
        verifyNoInteractions(outboxHelper);
    }

    private ModerationReport report(ModerationTargetType targetType, String targetId) {
        return ModerationReport.builder()
                .id(10)
                .reporterUserId(5)
                .targetType(targetType)
                .targetId(targetId)
                .targetUserId(7)
                .reasonCode("HARASSMENT")
                .status(ModerationReportStatus.IN_REVIEW)
                .build();
    }
}
