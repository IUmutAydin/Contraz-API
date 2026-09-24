package com.founder.debateapp.service.moderation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.dto.request.moderation.DebateModerationReportRequest;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.moderation.DebateModerationReportAcceptedResponse;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.moderation.ModerationTargetType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.event.moderation.ModerationReportCreatedEvent;
import com.founder.debateapp.exception.error.argument.ArgumentException;
import com.founder.debateapp.exception.error.chat.ChatException;
import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.error.moderation.ModerationException;
import com.founder.debateapp.kafka.outbox.OutboxHelper;
import com.founder.debateapp.mapper.debate.DebateMapper;
import com.founder.debateapp.mapper.document.DocumentMapper;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.mongo.DebateArgumentMongoRepository;
import com.founder.debateapp.repository.mongo.DebateMessageMongoRepository;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.ARGUMENT_NOT_FOUND;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.DEBATE_NOT_FOUND;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.MESSAGE_NOT_FOUND;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.MODERATION_EVIDENCE_FAILED;
import static com.founder.debateapp.exception.handler.BusinessErrorCodes.MODERATION_TARGET_INVALID;

@Service
@RequiredArgsConstructor
public class DebateReportService {

    private static final int CONTEXT_SIZE = 5;

    private final DebateRepository debateRepository;
    private final DebateMessageMongoRepository messageRepository;
    private final DebateArgumentMongoRepository argumentRepository;
    private final DebateDocumentHelper documentHelper;
    private final DebateMapper debateMapper;
    private final DocumentMapper documentMapper;
    private final OutboxHelper outboxHelper;
    private final ObjectMapper objectMapper;

    @Transactional
    public DebateModerationReportAcceptedResponse reportDebate(
            Integer reporterUserId,
            Integer debateId,
            DebateModerationReportRequest request) {
        var debate = findDebate(debateId);
        return publishReport(
                reporterUserId,
                ModerationTargetType.DEBATE,
                String.valueOf(debateId),
                debate.getCreatorId(),
                request,
                serialize(debateResponse(debate)));
    }

    @Transactional
    public DebateModerationReportAcceptedResponse reportChatMessage(
            Integer reporterUserId,
            Integer debateId,
            String messageId,
            DebateModerationReportRequest request) {
        documentHelper.ensureReadAccess(debateId, reporterUserId);
        var debate = findDebate(debateId);
        var target = messageRepository.findByMessageId(debateId, messageId)
                .filter(message -> !message.isDeleted())
                .orElseThrow(() -> new ChatException(MESSAGE_NOT_FOUND));
        var before = messageRepository.findMessagesBefore(
                debateId, target.getCreatedAt(), CONTEXT_SIZE);
        var after = messageRepository.findMessagesAfter(
                debateId, target.getCreatedAt(), CONTEXT_SIZE);
        var messages = new ArrayList<ChatMessageResponse>(before.size() + after.size() + 1);

        for (var message : before) {
            messages.add(documentMapper.toChatMessageResponse(message));
        }
        messages.add(documentMapper.toChatMessageResponse(target));
        for (var message : after) {
            messages.add(documentMapper.toChatMessageResponse(message));
        }

        var targetUserId = target.getUser() == null ? null : target.getUser().getUserId();
        return publishReport(
                reporterUserId,
                ModerationTargetType.CHAT,
                debateId + ":" + messageId,
                targetUserId,
                request,
                serialize(new DebateContentModerationEvidence(
                        debateResponse(debate), messages, List.of())));
    }

    @Transactional
    public DebateModerationReportAcceptedResponse reportArgument(
            Integer reporterUserId,
            Integer debateId,
            String argumentId,
            DebateModerationReportRequest request) {
        documentHelper.ensureReadAccess(debateId, reporterUserId);
        var debate = findDebate(debateId);
        var target = argumentRepository.findByArgumentId(debateId, argumentId)
                .filter(argument -> !argument.isDeleted())
                .orElseThrow(() -> new ArgumentException(ARGUMENT_NOT_FOUND));
        var before = argumentRepository.findArgumentsBefore(
                debateId, target.getCreatedAt(), CONTEXT_SIZE);
        var after = argumentRepository.findArgumentsAfter(
                debateId, target.getCreatedAt(), CONTEXT_SIZE);
        var arguments = new ArrayList<ArgumentResponse>(before.size() + after.size() + 1);

        for (var argument : before) {
            arguments.add(documentMapper.toArgumentResponse(argument, Map.of()));
        }
        arguments.add(documentMapper.toArgumentResponse(target, Map.of()));
        for (var argument : after) {
            arguments.add(documentMapper.toArgumentResponse(argument, Map.of()));
        }

        var targetUserId = target.getUser() == null ? null : target.getUser().getUserId();
        return publishReport(
                reporterUserId,
                ModerationTargetType.ARGUMENT,
                debateId + ":" + argumentId,
                targetUserId,
                request,
                serialize(new DebateContentModerationEvidence(
                        debateResponse(debate), List.of(), arguments)));
    }

    private DebateModerationReportAcceptedResponse publishReport(
            Integer reporterUserId,
            ModerationTargetType category,
            String targetId,
            Integer targetUserId,
            DebateModerationReportRequest request,
            String evidence) {
        if (reporterUserId == null
                || category == null
                || targetId == null || targetId.isBlank()
                || targetUserId == null) {
            throw new ModerationException(MODERATION_TARGET_INVALID);
        }
        var requestId = UUID.randomUUID();
        var event = ModerationReportCreatedEvent.builder()
                .requestId(requestId)
                .reporterUserId(reporterUserId)
                .category(category)
                .targetId(targetId)
                .targetUserId(targetUserId)
                .reasonCode(request.reasonCode())
                .description(request.description())
                .evidence(evidence)
                .occurredAt(Instant.now())
                .build();

        outboxHelper.saveOutbox(
                requestId.toString(),
                "moderation",
                EventType.MODERATION_REPORT_CREATED,
                event);
        return DebateModerationReportAcceptedResponse.builder()
                .requestId(requestId)
                .build();
    }

    private DebateDetailResponse debateResponse(Debate debate) {
        var creator = documentHelper.resolveUserEmbed(debate.getCreatorId());
        return debateMapper.toResponse(debate).withCreator(
                DebateDetailResponse.CreatorInfo.builder()
                        .userId(debate.getCreatorId())
                        .firstName(creator == null ? null : creator.getFirstName())
                        .lastName(creator == null ? null : creator.getLastName())
                        .userName(creator == null ? null : creator.getUserName())
                        .profilePictureId(creator == null ? null : creator.getProfilePictureId())
                        .build());
    }

    private Debate findDebate(Integer debateId) {
        return debateRepository.findByIdAndDeletedFalse(debateId)
                .orElseThrow(() -> new DebateException(DEBATE_NOT_FOUND));
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new ModerationException(MODERATION_EVIDENCE_FAILED, exception);
        }
    }
}
