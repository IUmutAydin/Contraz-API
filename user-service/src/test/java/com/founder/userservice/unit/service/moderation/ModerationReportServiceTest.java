package com.founder.userservice.unit.service.moderation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.dto.response.moderation.ModerationReportResponse;
import com.founder.userservice.entity.moderation.ModerationReport;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.kafka.inbound.moderation.ModerationReportCreatedEvent;
import com.founder.userservice.mapper.moderation.ModerationMapper;
import com.founder.userservice.repository.moderation.ModerationReportRepository;
import com.founder.userservice.service.moderation.ModerationReportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModerationReportServiceTest {

    @Mock
    private ModerationReportRepository reportRepository;
    @Mock
    private ModerationMapper moderationMapper;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private ModerationReportService reportService;

    @Test
    void saveReport_duplicateRequestIsIgnored() {
        var requestId = UUID.randomUUID();
        when(reportRepository.findBySourceRequestId(requestId))
                .thenReturn(Optional.of(ModerationReport.builder().sourceRequestId(requestId).build()));

        reportService.saveReport(event(requestId));

        verify(reportRepository, never()).save(any(ModerationReport.class));
    }

    @Test
    void saveReport_newRequestIsPersisted() {
        var requestId = UUID.randomUUID();
        var event = event(requestId);
        var report = ModerationReport.builder().sourceRequestId(requestId).build();
        when(reportRepository.findBySourceRequestId(requestId)).thenReturn(Optional.empty());
        when(moderationMapper.toReport(event)).thenReturn(report);

        reportService.saveReport(event);

        verify(reportRepository).save(report);
    }

    @Test
    void list_withStatusUsesStatusQuery() {
        var pageable = PageRequest.of(0, 20);
        var report = ModerationReport.builder().id(10).status(ModerationReportStatus.IN_REVIEW).build();
        var response = ModerationReportResponse.builder().id(10).status(ModerationReportStatus.IN_REVIEW).build();
        when(reportRepository.findAllByStatusAndDeletedFalse(ModerationReportStatus.IN_REVIEW, pageable))
                .thenReturn(new PageImpl<>(List.of(report), pageable, 1));
        when(moderationMapper.toResponse(report, objectMapper)).thenReturn(response);

        var result = reportService.list(ModerationReportStatus.IN_REVIEW, pageable);

        assertThat(result.getContent()).containsExactly(response);
        verify(reportRepository).findAllByStatusAndDeletedFalse(ModerationReportStatus.IN_REVIEW, pageable);
    }

    @Test
    void get_missingReportThrows() {
        when(reportRepository.findByIdAndDeletedFalse(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.get(99)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void dismiss_movesInReviewReportToDismissed() {
        var report = ModerationReport.builder()
                .id(10)
                .status(ModerationReportStatus.IN_REVIEW)
                .build();
        when(reportRepository.findByIdAndDeletedFalse(10)).thenReturn(Optional.of(report));

        reportService.dismiss(10);

        assertThat(report.getStatus()).isEqualTo(ModerationReportStatus.DISMISSED);
        verify(reportRepository).save(report);
    }

    private ModerationReportCreatedEvent event(UUID requestId) {
        return new ModerationReportCreatedEvent(
                requestId,
                5,
                ModerationTargetType.DEBATE,
                "42",
                7,
                "HARASSMENT",
                "description",
                "{}",
                null);
    }
}
