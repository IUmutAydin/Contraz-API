package com.founder.debateservice.service.document;

import com.founder.debateservice.document.debate.DebateMessageDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateservice.dto.request.debate.ChatMessageRequest;
import com.founder.debateservice.dto.response.debate.ChatMessageResponse;
import com.founder.debateservice.dto.response.debate.ChatPageResponse;
import com.founder.debateservice.exception.error.chat.ChatException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateMessageMongoRepository;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final DebateMessageMongoRepository repository;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;
    private final WsPublisher wsPublisher;

    public ChatMessageResponse sendMessage(Integer debateId, Integer userId, ChatMessageRequest request) {
        helper.ensureLiveAccepted(debateId, userId);
        var reply = resolveNewReply(debateId, request.replyTo());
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
        var response = toResponse(msg, reply);
        wsPublisher.publishToDebate(debateId, "CHAT_MESSAGE_SENT", response);
        return response;
    }

    public ChatMessageResponse editMessage(Integer debateId, String messageId, Integer userId, ChatMessageEditRequest request) {
        helper.ensureLiveAccepted(debateId, userId);
        var msg = repository.findByMessageId(debateId, messageId)
                .orElseThrow(() -> new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND));
        if (msg.isDeleted()) {
            throw new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND);
        }
        if (!msg.getUser().getUserId().equals(userId)) {
            throw new ChatException(BusinessErrorCodes.CONTENT_OWNER_REQUIRED);
        }

        repository.updateMessageContent(debateId, messageId, request.content(), Instant.now());
        var response = repository.findByMessageId(debateId, messageId)
                .map(updated -> toResponse(debateId, updated))
                .orElseThrow(() -> new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND));
        wsPublisher.publishToDebate(debateId, "CHAT_MESSAGE_EDITED", response);
        return response;
    }

    public void deleteMessage(Integer debateId, String messageId, Integer userId) {
        helper.ensureLiveAccepted(debateId, userId);
        var msg = repository.findByMessageId(debateId, messageId)
                .orElseThrow(() -> new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND));
        if (!msg.getUser().getUserId().equals(userId)) {
            throw new ChatException(BusinessErrorCodes.CONTENT_OWNER_REQUIRED);
        }

        repository.softDeleteMessage(debateId, messageId);
        wsPublisher.publishToDebate(debateId, "CHAT_MESSAGE_DELETED",
                Map.of("messageId", messageId));
    }

    public void deleteByAdmin(Integer debateId, String messageId) {
        var msg = repository.findByMessageId(debateId, messageId)
                .orElseThrow(() -> new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND));
        if (msg.isDeleted()) {
            return;
        }

        repository.softDeleteMessage(debateId, messageId);
    }

    public void restoreMessage(Integer debateId, String messageId) {
        var msg = repository.findByMessageId(debateId, messageId)
                .orElseThrow(() -> new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND));
        if (!msg.isDeleted()) {
            return;
        }

        repository.restoreMessage(debateId, messageId);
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
                    toResponses(debateId, messages),
                    hasOlder,
                    false
            );
        }

        var cursorMsg = repository.findByMessageId(debateId, cursor)
                .orElseThrow(() -> new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND));
        var cursorCreatedAt = cursorMsg.getCreatedAt();

        if ("AFTER".equalsIgnoreCase(direction)) {
            var messages = repository.findMessagesAfter(debateId, cursorCreatedAt, fetchLimit);
            boolean hasNewer = messages.size() > capped;
            if (hasNewer) messages = messages.subList(0, capped);
            return documentMapper.toChatPageResponse(
                    toResponses(debateId, messages),
                    false,
                    hasNewer
            );
        }

        var messages = repository.findMessagesBefore(debateId, cursorCreatedAt, fetchLimit);
        boolean hasOlder = messages.size() > capped;
        if (hasOlder) messages = messages.subList(0, capped);
        return documentMapper.toChatPageResponse(
                toResponses(debateId, messages),
                hasOlder,
                false
        );
    }

    private DebateMessageDocument resolveNewReply(Integer debateId, String replyTo) {
        if (replyTo == null) return null;
        var reply = repository.findByMessageId(debateId, replyTo)
                .orElseThrow(() -> new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND));
        if (reply.isDeleted()) {
            throw new ChatException(BusinessErrorCodes.MESSAGE_NOT_FOUND);
        }
        return reply;
    }

    private ChatMessageResponse toResponse(Integer debateId, DebateMessageDocument message) {
        if (message.getReplyTo() == null) {
            return documentMapper.toChatMessageResponse(message);
        }
        var reply = repository.findByMessageId(debateId, message.getReplyTo()).orElse(null);
        return toResponse(message, reply);
    }

    private ChatMessageResponse toResponse(DebateMessageDocument message, DebateMessageDocument reply) {
        if (message.getReplyTo() == null) {
            return documentMapper.toChatMessageResponse(message);
        }
        var preview = reply == null
                ? documentMapper.toDeletedReplyPreview(message.getReplyTo())
                : documentMapper.toChatReplyPreview(reply);
        return documentMapper.toChatMessageResponse(message, preview);
    }

    private List<ChatMessageResponse> toResponses(Integer debateId, List<DebateMessageDocument> messages) {
        var replyIds = new LinkedHashSet<String>();
        for (var message : messages) {
            if (message.getReplyTo() != null) {
                replyIds.add(message.getReplyTo());
            }
        }

        var repliesById = new HashMap<String, DebateMessageDocument>();
        for (var reply : repository.findByMessageIds(debateId, replyIds)) {
            repliesById.put(reply.getMessageId(), reply);
        }

        var responses = new ArrayList<ChatMessageResponse>(messages.size());
        for (var message : messages) {
            responses.add(toResponse(message, repliesById.get(message.getReplyTo())));
        }
        return responses;
    }
}
