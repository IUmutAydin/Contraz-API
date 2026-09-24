package com.founder.userservice.service.moderation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.dto.response.moderation.ModerationReportResponse;
import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.exception.error.moderation.ModerationException;
import com.founder.userservice.kafka.inbound.moderation.ModerationReportCreatedEvent;
import com.founder.userservice.mapper.moderation.ModerationMapper;
import com.founder.userservice.repository.moderation.ModerationReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.Predicate;

import java.util.ArrayList;
import java.util.UUID;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_REPORT_NOT_FOUND;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_REPORT_STATE_INVALID;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.MODERATION_TARGET_INVALID;

@Service
@RequiredArgsConstructor
public class ModerationReportService {

    private final ModerationReportRepository reportRepository;
    private final ModerationMapper moderationMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public void saveReport(ModerationReportCreatedEvent event) {
        if (reportRepository.findBySourceRequestId(event.requestId()).isPresent()) {
            return;
        }
        validateTarget(event.reporterUserId(), event.category(), event.targetId(), event.targetUserId());
        reportRepository.save(moderationMapper.toReport(event));
    }

    @Transactional
    public UUID createReport(
            Integer reporterUserId,
            ModerationTargetType targetType,
            String targetId,
            Integer targetUserId,
            String reasonCode,
            String description,
            String evidence) {
        validateTarget(reporterUserId, targetType, targetId, targetUserId);
        UUID requestId = UUID.randomUUID();
        reportRepository.save(ModerationReport.builder()
                .sourceRequestId(requestId)
                .reporterUserId(reporterUserId)
                .targetType(targetType)
                .targetId(targetId)
                .targetUserId(targetUserId)
                .reasonCode(reasonCode)
                .description(description)
                .evidence(evidence == null ? "{}" : evidence)
                .status(ModerationReportStatus.IN_REVIEW)
                .build());
        return requestId;
    }

    @Transactional(readOnly = true)
    public Page<ModerationReportResponse> list(
            ModerationReportStatus status,
            Pageable pageable) {
        var reports = status == null
                ? reportRepository.findAllByDeletedFalse(pageable)
                : reportRepository.findAllByStatusAndDeletedFalse(status, pageable);
        return reports.map(report -> moderationMapper.toResponse(report, objectMapper));
    }

    @Transactional(readOnly = true)
    public Page<ModerationReportResponse> list(
            ModerationReportStatus status,
            Integer reporterUserId,
            ModerationTargetType targetType,
            String targetId,
            Integer targetUserId,
            Pageable pageable) {
        Specification<ModerationReport> specification =
                (root, query, criteriaBuilder) -> {
                    var predicates = new ArrayList<Predicate>();
                    predicates.add(criteriaBuilder.isFalse(root.get("deleted")));
                    if (status != null) {
                        predicates.add(criteriaBuilder.equal(root.get("status"), status));
                    }
                    if (reporterUserId != null) {
                        predicates.add(criteriaBuilder.equal(root.get("reporterUserId"), reporterUserId));
                    }
                    if (targetType != null) {
                        predicates.add(criteriaBuilder.equal(root.get("targetType"), targetType));
                    }
                    if (targetId != null && !targetId.isBlank()) {
                        predicates.add(criteriaBuilder.equal(root.get("targetId"), targetId));
                    }
                    if (targetUserId != null) {
                        predicates.add(criteriaBuilder.equal(root.get("targetUserId"), targetUserId));
                    }
                    return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
                };
        return reportRepository.findAll(specification, pageable)
                .map(report -> moderationMapper.toResponse(report, objectMapper));
    }

    @Transactional(readOnly = true)
    public ModerationReportResponse get(Integer reportId) {
        return reportRepository.findByIdAndDeletedFalse(reportId)
                .map(report -> moderationMapper.toResponse(report, objectMapper))
                .orElseThrow(() -> new ModerationException(MODERATION_REPORT_NOT_FOUND));
    }

    @Transactional
    public void dismiss(Integer reportId) {
        var report = reportRepository.findByIdAndDeletedFalse(reportId)
                .orElseThrow(() -> new ModerationException(MODERATION_REPORT_NOT_FOUND));
        if (report.getStatus() == ModerationReportStatus.DISMISSED) {
            return;
        }
        if (report.getStatus() != ModerationReportStatus.IN_REVIEW) {
            throw new ModerationException(MODERATION_REPORT_STATE_INVALID);
        }
        report.setStatus(ModerationReportStatus.DISMISSED);
        reportRepository.save(report);
    }

    private void validateTarget(
            Integer reporterUserId,
            ModerationTargetType targetType,
            String targetId,
            Integer targetUserId) {
        if (reporterUserId == null
                || targetType == null
                || targetId == null || targetId.isBlank()
                || targetUserId == null) {
            throw new ModerationException(MODERATION_TARGET_INVALID);
        }
    }
}
