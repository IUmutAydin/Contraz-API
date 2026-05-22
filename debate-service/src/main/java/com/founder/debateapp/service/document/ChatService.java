package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateMessageDocument;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.ChatPageResponse;
import com.founder.debateapp.exception.error.debate.MessageNotFoundException;
import com.founder.debateapp.exception.error.debate.NotOwnerException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateMessageMongoRepository;
import com.founder.debateapp.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final String TOPIC_DEBATE = "/topic/debate/%d";

    private final DebateMessageMongoRepository repository;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;
    private final WsPublisher wsPublisher;

    public ChatMessageResponse sendMessage(Integer debateId, Integer userId, ChatMessageRequest request) {
        helper.ensureAccepted(debateId, userId);
        var userEmbed = helper.resolveUserEmbed(userId);
        var msg = DebateMessageDocument.builder()
                .messageId(UUID.randomUUID().toString())
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(userEmbed)
                .content(request.content())
                .replyTo(request.replyTo())
                .createdAt(Instant.now())
                .build();
        repository.save(msg);
        var response = documentMapper.toChatMessageResponse(msg);
        wsPublisher.publish(TOPIC_DEBATE.formatted(debateId), "CHAT_MESSAGE_SENT", debateId, response);
        return response;
    }

    public ChatMessageResponse editMessage(Integer debateId, String messageId, Integer userId, ChatMessageEditRequest request) {
        helper.ensureAccepted(debateId, userId);
        var msg = repository.findByMessageId(debateId, messageId)
                .orElseThrow(MessageNotFoundException::new);
        if (msg.isDeleted()) {
            throw new MessageNotFoundException();
        }
        if (!msg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }

        repository.updateMessageContent(debateId, messageId, request.content(), Instant.now());
        var response = repository.findByMessageId(debateId, messageId)
                .map(documentMapper::toChatMessageResponse)
                .orElseThrow(MessageNotFoundException::new);
        wsPublisher.publish(TOPIC_DEBATE.formatted(debateId), "CHAT_MESSAGE_EDITED", debateId, response);
        return response;
    }

    public void deleteMessage(Integer debateId, String messageId, Integer userId) {
        helper.ensureAccepted(debateId, userId);
        var msg = repository.findByMessageId(debateId, messageId)
                .orElseThrow(MessageNotFoundException::new);
        if (!msg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }

        repository.softDeleteMessage(debateId, messageId);
        wsPublisher.publish(TOPIC_DEBATE.formatted(debateId), "CHAT_MESSAGE_DELETED", debateId,
                Map.of("messageId", messageId, "deletedBy", userId));
    }

    public ChatPageResponse getMessages(Integer debateId, Integer userId, String cursor, String direction, int limit) {
        helper.ensureReadAccess(debateId, userId);
        int capped = Math.min(Math.max(limit, 1), 100);
        int fetchLimit = capped + 1;

        if (cursor == null) {
            var messages = repository.findRecentMessages(debateId, fetchLimit);
            boolean hasOlder = messages.size() > capped;
            if (hasOlder) messages = messages.subList(0, capped);
            return documentMapper.toChatPageResponse(
                    messages.stream().map(documentMapper::toChatMessageResponse).toList(),
                    hasOlder,
                    false
            );
        }

        var cursorMsg = repository.findByMessageId(debateId, cursor)
                .orElseThrow(MessageNotFoundException::new);
        var cursorCreatedAt = cursorMsg.getCreatedAt();

        if ("AFTER".equalsIgnoreCase(direction)) {
            var messages = repository.findMessagesAfter(debateId, cursorCreatedAt, fetchLimit);
            boolean hasNewer = messages.size() > capped;
            if (hasNewer) messages = messages.subList(0, capped);
            return documentMapper.toChatPageResponse(
                    messages.stream().map(documentMapper::toChatMessageResponse).toList(),
                    false,
                    hasNewer
            );
        }

        var messages = repository.findMessagesBefore(debateId, cursorCreatedAt, fetchLimit);
        boolean hasOlder = messages.size() > capped;
        if (hasOlder) messages = messages.subList(0, capped);
        return documentMapper.toChatPageResponse(
                messages.stream().map(documentMapper::toChatMessageResponse).toList(),
                hasOlder,
                false
        );
    }
}
