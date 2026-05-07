package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.embed.MessageItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.ChatPageResponse;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateChatMongoRepository;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final DebateChatMongoRepository repository;
    private final SessionService sessionService;
    private final ParticipantDocumentService participantDocumentService;
    private final DocumentMapper documentMapper;
    private final MongoUserProfileRepository userProfileRepository;

    public ChatMessageResponse sendMessage(Integer debateId, Integer userId, ChatMessageRequest request) {
        checkDebateAccess(debateId, userId);
        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        var userEmbed = profile != null ? documentMapper.toUserEmbed(profile) : UserEmbed.builder().userId(userId).build();
        var doc = findOrCreate(debateId);
        var msg = MessageItem.builder()
                .messageId(UUID.randomUUID().toString())
                .user(userEmbed)
                .content(request.content())
                .replyTo(request.replyTo())
                .createdAt(Instant.now())
                .deleted(false)
                .build();
        doc.getMessages().add(msg);
        repository.save(doc);
        return documentMapper.toChatMessageResponse(msg);
    }

    public ChatMessageResponse editMessage(Integer debateId, String messageId, Integer userId, ChatMessageEditRequest request) {
        checkDebateAccess(debateId, userId);
        var msg = repository.findMessageById(debateId, messageId)
                .orElseThrow(MessageNotFoundException::new);
        if (Boolean.TRUE.equals(msg.getDeleted())) {
            throw new MessageNotFoundException();
        }
        if (!msg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }

        var doc = repository.findByDebateId(debateId)
                .orElseThrow(MessageNotFoundException::new);
        doc.getMessages().stream()
                .filter(m -> m.getMessageId().equals(messageId))
                .findFirst()
                .ifPresent(m -> {
                    m.setContent(request.content());
                    m.setEditedAt(Instant.now());
                });
        repository.save(doc);
        return repository.findMessageById(debateId, messageId)
                .map(documentMapper::toChatMessageResponse)
                .orElseThrow(MessageNotFoundException::new);
    }

    public void deleteMessage(Integer debateId, String messageId, Integer userId) {
        checkDebateAccess(debateId, userId);
        var msg = repository.findMessageById(debateId, messageId)
                .orElseThrow(MessageNotFoundException::new);
        if (!msg.getUser().getUserId().equals(userId)) {
            throw new NotOwnerException();
        }

        var doc = repository.findByDebateId(debateId)
                .orElseThrow(MessageNotFoundException::new);
        doc.getMessages().stream()
                .filter(m -> m.getMessageId().equals(messageId))
                .findFirst()
                .ifPresent(m -> {
                    m.setDeleted(true);
                    m.setContent(null);
                });
        repository.save(doc);
    }

    public ChatPageResponse getMessages(Integer debateId, String cursor, String direction, int limit) {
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

        var cursorMsg = repository.findMessageById(debateId, cursor)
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

    private void checkDebateAccess(Integer debateId, Integer userId) {
        var session = sessionService.findByDebateIdOrThrow(debateId);
        var visibility = session.getVisibility();
        if ("PUBLIC".equals(visibility)) return;
        if ("INVITE_ONLY".equals(visibility)) {
            if (!participantDocumentService.isParticipant(debateId, userId)) {
                throw new DebateAccessDeniedException();
            }
        }
    }

    private DebateChatDocument findOrCreate(Integer debateId) {
        return repository.findByDebateId(debateId)
                .orElseGet(() -> repository.save(DebateChatDocument.builder()
                        .session(SessionEmbed.builder().debateId(debateId).build())
                        .build()));
    }
}
