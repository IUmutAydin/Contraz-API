package com.founder.debateservice.unit.service.moderation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateservice.document.debate.DebateArgumentDocument;
import com.founder.debateservice.document.debate.DebateMessageDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.service.moderation.DebateContentModerationEvidence;
import com.founder.debateservice.dto.request.moderation.DebateModerationReportRequest;
import com.founder.debateservice.dto.response.debate.ArgumentResponse;
import com.founder.debateservice.dto.response.debate.ChatMessageResponse;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.moderation.ModerationTargetType;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.event.moderation.ModerationReportCreatedEvent;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.mongo.DebateArgumentMongoRepository;
import com.founder.debateservice.repository.mongo.DebateMessageMongoRepository;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.moderation.DebateReportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateReportServiceTest {

    @Mock
    private DebateRepository debateRepository;
    @Mock
    private DebateMessageMongoRepository messageRepository;
    @Mock
    private DebateArgumentMongoRepository argumentRepository;
    @Mock
    private DebateDocumentHelper documentHelper;
    @Mock
    private DebateMapper debateMapper;
    @Mock
    private DocumentMapper documentMapper;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private DebateReportService reportService;

    @Test
    void create_snapshotsDebateAndPublishesReportEvent() throws JsonProcessingException {
        var debate = Debate.builder()
                .id(42)
                .creatorId(7)
                .title("Debate title")
                .description("Debate description")
                .rules("Rules")
                .build();
        when(debateRepository.findByIdAndDeletedFalse(42)).thenReturn(Optional.of(debate));
        stubDebateResponse(debate);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"debateId\":42}");

        var response = reportService.reportDebate(5, 42,
                new DebateModerationReportRequest("HARASSMENT", "Report description"));

        var eventCaptor = ArgumentCaptor.forClass(Object.class);
        var aggregateIdCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxHelper).saveOutbox(
                aggregateIdCaptor.capture(),
                eq("moderation"),
                eq(EventType.MODERATION_REPORT_CREATED),
                eventCaptor.capture());

        var event = (ModerationReportCreatedEvent) eventCaptor.getValue();
        assertThat(aggregateIdCaptor.getValue()).isEqualTo(event.requestId().toString());
        assertThat(response.requestId()).isEqualTo(event.requestId());
        assertThat(event.reporterUserId()).isEqualTo(5);
        assertThat(event.category()).isEqualTo(ModerationTargetType.DEBATE);
        assertThat(event.targetId()).isEqualTo("42");
        assertThat(event.targetUserId()).isEqualTo(7);
        assertThat(event.reasonCode()).isEqualTo("HARASSMENT");
        assertThat(event.description()).isEqualTo("Report description");
        assertThat(event.evidence()).isEqualTo("{\"debateId\":42}");
        verify(objectMapper).writeValueAsString(any(DebateDetailResponse.class));
    }

    @Test
    void createChat_snapshotsTargetAndFiveMessageContext() throws JsonProcessingException {
        var debate = debate(42);
        var target = DebateMessageDocument.builder()
                .messageId("message-6")
                .session(SessionEmbed.builder().debateId(42).build())
                .user(UserEmbed.builder().userId(7).build())
                .content("Target message")
                .createdAt(Instant.parse("2026-09-22T10:00:00Z"))
                .build();
        when(debateRepository.findByIdAndDeletedFalse(42)).thenReturn(Optional.of(debate));
        stubDebateResponse(debate);
        when(messageRepository.findByMessageId(42, "message-6")).thenReturn(Optional.of(target));
        when(messageRepository.findMessagesBefore(42, target.getCreatedAt(), 5))
                .thenReturn(List.of());
        when(messageRepository.findMessagesAfter(42, target.getCreatedAt(), 5))
                .thenReturn(List.of());
        when(documentMapper.toChatMessageResponse(target))
                .thenReturn(ChatMessageResponse.builder()
                        .messageId(target.getMessageId())
                        .content(target.getContent())
                        .build());
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"category\":\"CHAT\"}");

        reportService.reportChatMessage(5, 42, "message-6",
                new DebateModerationReportRequest("HARASSMENT", "Report description"));

        var eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(outboxHelper).saveOutbox(any(), eq("moderation"),
                eq(EventType.MODERATION_REPORT_CREATED), eventCaptor.capture());
        var event = (ModerationReportCreatedEvent) eventCaptor.getValue();
        assertThat(event.category()).isEqualTo(ModerationTargetType.CHAT);
        assertThat(event.targetId()).isEqualTo("42:message-6");
        assertThat(event.targetUserId()).isEqualTo(7);

        var evidenceCaptor = ArgumentCaptor.forClass(Object.class);
        verify(objectMapper).writeValueAsString(evidenceCaptor.capture());
        var evidence = (DebateContentModerationEvidence) evidenceCaptor.getValue();
        assertThat(evidence.debate().id()).isEqualTo(42);
        assertThat(evidence.messages()).hasSize(1);
        assertThat(evidence.messages().get(0).messageId()).isEqualTo("message-6");
        assertThat(evidence.arguments()).isEmpty();
    }

    @Test
    void createArgument_snapshotsTargetAndContext() throws JsonProcessingException {
        var debate = debate(42);
        var target = DebateArgumentDocument.builder()
                .argumentId("argument-6")
                .session(SessionEmbed.builder().debateId(42).build())
                .user(UserEmbed.builder().userId(8).build())
                .side("FOR")
                .content("Target argument")
                .createdAt(Instant.parse("2026-09-22T10:00:00Z"))
                .build();
        when(debateRepository.findByIdAndDeletedFalse(42)).thenReturn(Optional.of(debate));
        stubDebateResponse(debate);
        when(argumentRepository.findByArgumentId(42, "argument-6")).thenReturn(Optional.of(target));
        when(argumentRepository.findArgumentsBefore(42, target.getCreatedAt(), 5))
                .thenReturn(List.of());
        when(argumentRepository.findArgumentsAfter(42, target.getCreatedAt(), 5))
                .thenReturn(List.of());
        when(documentMapper.toArgumentResponse(target, Map.of(), null))
                .thenReturn(ArgumentResponse.builder()
                        .argumentId(target.getArgumentId())
                        .side(target.getSide())
                        .build());
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"category\":\"ARGUMENT\"}");

        reportService.reportArgument(5, 42, "argument-6",
                new DebateModerationReportRequest("HATE_SPEECH", null));

        var eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(outboxHelper).saveOutbox(any(), eq("moderation"),
                eq(EventType.MODERATION_REPORT_CREATED), eventCaptor.capture());
        var event = (ModerationReportCreatedEvent) eventCaptor.getValue();
        assertThat(event.category()).isEqualTo(ModerationTargetType.ARGUMENT);
        assertThat(event.targetId()).isEqualTo("42:argument-6");
        assertThat(event.targetUserId()).isEqualTo(8);

        var evidenceCaptor = ArgumentCaptor.forClass(Object.class);
        verify(objectMapper).writeValueAsString(evidenceCaptor.capture());
        var evidence = (DebateContentModerationEvidence) evidenceCaptor.getValue();
        assertThat(evidence.messages()).isEmpty();
        assertThat(evidence.arguments()).hasSize(1);
        assertThat(evidence.arguments().get(0).argumentId()).isEqualTo("argument-6");
        assertThat(evidence.arguments().get(0).side()).isEqualTo("FOR");
    }

    @Test
    void create_missingDebateThrows() {
        when(debateRepository.findByIdAndDeletedFalse(42)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.reportDebate(5, 42,
                new DebateModerationReportRequest("HARASSMENT", null)))
                .isInstanceOf(DebateException.class);

        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    private Debate debate(Integer id) {
        return Debate.builder()
                .id(id)
                .creatorId(7)
                .title("Debate title")
                .build();
    }

    private void stubDebateResponse(Debate debate) {
        when(debateMapper.toResponse(debate)).thenReturn(DebateDetailResponse.builder()
                .id(debate.getId())
                .title(debate.getTitle())
                .build());
        when(documentHelper.resolveUserEmbed(debate.getCreatorId()))
                .thenReturn(UserEmbed.builder().userId(debate.getCreatorId()).build());
    }
}
