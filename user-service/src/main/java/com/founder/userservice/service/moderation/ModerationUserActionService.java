package com.founder.userservice.service.moderation;

import com.founder.userservice.dto.request.moderation.ModerationUserActionRequest;
import com.founder.userservice.dto.response.moderation.ModerationUserActionResponse;
import com.founder.userservice.entity.moderation.ModerationActionDecision;
import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationUserAction;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.event.moderation.ModerationUserActionAppliedEvent;
import com.founder.userservice.exception.error.moderation.ModerationException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.moderation.ModerationMapper;
import com.founder.userservice.repository.moderation.ModerationReportRepository;
import com.founder.userservice.repository.moderation.ModerationUserActionRepository;
import com.founder.userservice.service.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_ACTION_INVALID;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_REPORT_NOT_FOUND;

@Service
@RequiredArgsConstructor
public class ModerationUserActionService {

    private final ModerationUserActionRepository actionRepository;
    private final ModerationReportRepository reportRepository;
    private final ModerationMapper moderationMapper;
    private final OutboxHelper outboxHelper;
    private final UserService userService;

    @Transactional
    public ModerationUserActionResponse apply(
            Integer reportId,
            Integer adminUserId,
            ModerationUserActionRequest request) {
        var report = reportRepository.findByIdAndDeletedFalse(reportId)
                .orElseThrow(() -> new ModerationException(MODERATION_REPORT_NOT_FOUND));

        if (request == null
                || request.decision() == null
                || report.getTargetUserId() == null) {
            throw new ModerationException(MODERATION_ACTION_INVALID);
        }

        var actionTime = Instant.now();
        var action = saveAction(report, adminUserId, request, actionTime);

        if (request.decision() == ModerationActionDecision.TEMP_BAN
                || request.decision() == ModerationActionDecision.PERMANENT_BAN) {
            userService.banUser(action.getTargetUserId(), action.getEndsAt());
        }

        outboxHelper.saveOutbox(
                String.valueOf(action.getId()),
                "moderation",
                EventType.MODERATION_USER_ACTION_APPLIED,
                ModerationUserActionAppliedEvent.builder()
                        .actionId(action.getId())
                        .reportId(reportId)
                        .decision(action.getDecision())
                        .category(report.getTargetType())
                        .targetId(report.getTargetId())
                        .targetUserId(action.getTargetUserId())
                        .endsAt(action.getEndsAt())
                        .occurredAt(actionTime)
                        .build());

        if (report.getStatus() != ModerationReportStatus.ACTIONED) {
            report.setStatus(ModerationReportStatus.ACTIONED);
            reportRepository.save(report);
        }

        return moderationMapper.toResponse(action);
    }

    private ModerationUserAction saveAction(
            ModerationReport report,
            Integer adminUserId,
            ModerationUserActionRequest request,
            Instant actionTime) {
        Instant endsAt = null;
        if (request.decision() == ModerationActionDecision.TEMP_BAN) {
            if (request.durationMs() == null || request.durationMs() <= 0) {
                throw new ModerationException(MODERATION_ACTION_INVALID);
            }
            endsAt = actionTime.plusMillis(request.durationMs());
        }

        var action = actionRepository.findByReportIdAndDeletedFalse(report.getId()).orElse(null);
        if (action != null && action.getDecision() != request.decision()) {
            if (action.getDecision() == ModerationActionDecision.PERMANENT_BAN
                    || (action.getDecision() == ModerationActionDecision.TEMP_BAN
                    && request.decision() == ModerationActionDecision.WARNING)) {
                throw new ModerationException(MODERATION_ACTION_INVALID);
            }
            action.setUpdatedByAdminId(adminUserId);
        }

        if (action == null) {
            action = ModerationUserAction.builder()
                    .reportId(report.getId())
                    .targetUserId(report.getTargetUserId())
                    .adminUserId(adminUserId)
                    .build();
        }

        action.setDecision(request.decision());
        action.setEndsAt(endsAt);
        action.setReasonCode(request.reasonCode());
        action.setNote(request.note());
        action.setTargetUserId(report.getTargetUserId());
        return actionRepository.save(action);
    }
}
