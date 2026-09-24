package com.founder.userservice.service.moderation;

import com.founder.userservice.dto.request.moderation.ModerationContentActionRequest;
import com.founder.userservice.dto.response.moderation.ModerationContentActionResponse;
import com.founder.userservice.entity.moderation.ModerationContentAction;
import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.event.moderation.ClubBannerRemovalRequestedEvent;
import com.founder.userservice.event.moderation.DebateContentRemovalRequestedEvent;
import com.founder.userservice.event.moderation.ProfilePictureRemovalRequestedEvent;
import com.founder.userservice.exception.error.moderation.ModerationException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.moderation.ModerationMapper;
import com.founder.userservice.repository.moderation.ModerationContentActionRepository;
import com.founder.userservice.repository.moderation.ModerationReportRepository;
import com.founder.userservice.service.club.ClubService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_ACTION_INVALID;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_REPORT_NOT_FOUND;

@Service
@RequiredArgsConstructor
public class ModerationContentActionService {

    private final ModerationContentActionRepository actionRepository;
    private final ModerationReportRepository reportRepository;
    private final ModerationMapper moderationMapper;
    private final OutboxHelper outboxHelper;
    private final ClubService clubService;

    @Transactional
    public ModerationContentActionResponse apply(
            Integer reportId,
            Integer adminUserId,
            ModerationContentActionRequest request) {
        var report = reportRepository.findByIdAndDeletedFalse(reportId)
                .orElseThrow(() -> new ModerationException(MODERATION_REPORT_NOT_FOUND));

        if (request == null
                || report.getTargetId() == null
                || report.getTargetId().isBlank()
                || report.getTargetType() == ModerationTargetType.PROFILE) {
            throw new ModerationException(MODERATION_ACTION_INVALID);
        }

        var action = actionRepository.findByReportIdAndDeletedFalse(reportId).orElse(null);
        if (action == null) {
            action = saveAction(report, adminUserId, request);

            if (report.getTargetType() == ModerationTargetType.CLUB) {
                applyClubRemoval(report);
            } else if (report.getTargetType() == ModerationTargetType.PROFILE_PICTURE) {
                applyProfilePictureRemoval(report, action);
            } else if (report.getTargetType() == ModerationTargetType.CLUB_BANNER) {
                applyClubBannerRemoval(report, action);
            } else if (report.getTargetType() == ModerationTargetType.DEBATE
                    || report.getTargetType() == ModerationTargetType.CHAT
                    || report.getTargetType() == ModerationTargetType.ARGUMENT) {
                requestDebateContentRemoval(report, action);
            }
        }

        if (report.getStatus() != ModerationReportStatus.ACTIONED) {
            report.setStatus(ModerationReportStatus.ACTIONED);
            reportRepository.save(report);
        }

        return moderationMapper.toResponse(action);
    }

    private ModerationContentAction saveAction(
            ModerationReport report,
            Integer adminUserId,
            ModerationContentActionRequest request) {
        return actionRepository.save(ModerationContentAction.builder()
                .reportId(report.getId())
                .targetUserId(report.getTargetUserId())
                .reasonCode(request.reasonCode())
                .note(request.note())
                .adminUserId(adminUserId)
                .build());
    }

    private void applyClubRemoval(ModerationReport report) {
        clubService.deleteByAdmin(parseTargetId(report.getTargetId()));
    }

    private void applyProfilePictureRemoval(
            ModerationReport report,
            ModerationContentAction action) {
        var userId = parseTargetId(report.getTargetId());
        outboxHelper.saveOutbox(
                String.valueOf(userId),
                "moderation.file",
                EventType.MODERATION_PROFILE_PICTURE_REMOVAL_REQUESTED,
                ProfilePictureRemovalRequestedEvent.builder()
                        .actionId(action.getId())
                        .reportId(report.getId())
                        .userId(userId)
                        .build());
    }

    private void applyClubBannerRemoval(
            ModerationReport report,
            ModerationContentAction action) {
        var clubId = parseTargetId(report.getTargetId());
        outboxHelper.saveOutbox(
                String.valueOf(clubId),
                "moderation.file",
                EventType.MODERATION_CLUB_BANNER_REMOVAL_REQUESTED,
                ClubBannerRemovalRequestedEvent.builder()
                        .actionId(action.getId())
                        .reportId(report.getId())
                        .clubId(clubId)
                        .build());
    }

    private void requestDebateContentRemoval(
            ModerationReport report,
            ModerationContentAction action) {
        var targetId = report.getTargetId();
        var aggregateId = targetId;
        if (report.getTargetType() != ModerationTargetType.DEBATE) {
            var separator = targetId.indexOf(':');
            if (separator <= 0) {
                throw new ModerationException(MODERATION_ACTION_INVALID);
            }
            aggregateId = targetId.substring(0, separator);
        }

        outboxHelper.saveOutbox(
                aggregateId,
                "moderation.debate",
                EventType.MODERATION_DEBATE_CONTENT_REMOVAL_REQUESTED,
                DebateContentRemovalRequestedEvent.builder()
                        .actionId(action.getId())
                        .reportId(report.getId())
                        .category(report.getTargetType())
                        .targetId(targetId)
                        .targetUserId(action.getTargetUserId())
                        .build());
    }

    private Integer parseTargetId(String targetId) {
        try {
            return Integer.valueOf(targetId);
        } catch (NumberFormatException exception) {
            throw new ModerationException(MODERATION_ACTION_INVALID, exception);
        }
    }
}
