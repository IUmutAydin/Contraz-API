package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.DebateMessageDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateservice.dto.request.debate.ChatMessageRequest;
import com.founder.debateservice.dto.response.debate.ChatMessageResponse;
import com.founder.debateservice.dto.response.debate.ChatPageResponse;
import com.founder.debateservice.dto.response.debate.ReplyPreviewResponse;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.chat.ChatException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateMessageMongoRepository;
import com.founder.debateservice.service.document.ChatService;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private DebateMessageMongoRepository repository;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private DebateDocumentHelper helper;

    @Mock
    private WsPublisher wsPublisher;

    @InjectMocks
    private ChatService service;

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder()
                .userId(userId)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .profilePictureId("pp-1")
                .build();
    }

    private DebateMessageDocument buildMessage(String messageId, Integer userId) {
        return DebateMessageDocument.builder()
                .messageId(messageId)
                .session(SessionEmbed.builder().debateId(1).build())
                .user(buildUserEmbed(userId))
                .content("Hello world")
                .createdAt(Instant.now())
                .deleted(false)
                .build();
    }

    private DebateMessageDocument buildMessageWithCreatedAt(String messageId, Integer userId, Instant createdAt) {
        return DebateMessageDocument.builder()
                .messageId(messageId)
                .session(SessionEmbed.builder().debateId(1).build())
                .user(buildUserEmbed(userId))
                .content("Hello world")
                .createdAt(createdAt)
                .deleted(false)
                .build();
    }

    private ChatMessageResponse buildMessageResponse(String messageId, Integer userId) {
        return new ChatMessageResponse(
                messageId,
                new ChatMessageResponse.UserInfo(userId, "John", "Doe", "johndoe", "pp-1"),
                "Hello world", null, Instant.now(), null, false
        );
    }

    private ChatMessageResponse buildMessageResponseWithContent(String messageId, Integer userId, String content) {
        return new ChatMessageResponse(
                messageId,
                new ChatMessageResponse.UserInfo(userId, "John", "Doe", "johndoe", "pp-1"),
                content, null, Instant.now(), null, false
        );
    }

    @Test
    void sendMessage_success_shouldCreateDocumentAndSave() {
        var userEmbed = buildUserEmbed(10);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        when(repository.save(any(DebateMessageDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = buildMessageResponse("msg-1", 10);
        when(documentMapper.toChatMessageResponse(any(DebateMessageDocument.class))).thenReturn(response);

        var result = service.sendMessage(1, 10, new ChatMessageRequest("Hello world", null));

        assertThat(result).isNotNull();
        assertThat(result.messageId()).isEqualTo("msg-1");
        assertThat(result.content()).isEqualTo("Hello world");
        assertThat(result.user().userId()).isEqualTo(10);
        assertThat(result.user().firstName()).isEqualTo("John");
        assertThat(result.deleted()).isFalse();
        verify(helper).ensureLiveAccepted(1, 10);
        verify(helper).resolveUserEmbed(10);
        verify(repository).save(any(DebateMessageDocument.class));
        verify(documentMapper).toChatMessageResponse(any(DebateMessageDocument.class));
        verify(wsPublisher).publishToDebate(eq(1), eq("CHAT_MESSAGE_SENT"), any(ChatMessageResponse.class));
    }

    @Test
    void sendMessage_withReply_shouldPublishReplyPreview() {
        var parent = buildMessage("parent-1", 20);
        var preview = ReplyPreviewResponse.builder()
                .id("parent-1")
                .content("Hello world")
                .createdAt(parent.getCreatedAt())
                .build();
        var response = ChatMessageResponse.builder()
                .messageId("msg-1")
                .content("Reply")
                .replyTo(preview)
                .createdAt(Instant.now())
                .build();
        when(repository.findByMessageId(1, "parent-1")).thenReturn(Optional.of(parent));
        when(helper.resolveUserEmbed(10)).thenReturn(buildUserEmbed(10));
        when(repository.save(any(DebateMessageDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        when(documentMapper.toChatReplyPreview(parent)).thenReturn(preview);
        when(documentMapper.toChatMessageResponse(any(DebateMessageDocument.class), eq(preview)))
                .thenReturn(response);

        var result = service.sendMessage(1, 10, new ChatMessageRequest("Reply", "parent-1"));

        assertThat(result.replyTo()).isEqualTo(preview);
        verify(wsPublisher).publishToDebate(1, "CHAT_MESSAGE_SENT", response);
    }

    @Test
    void sendMessage_missingReply_shouldThrowMessageNotFound() {
        when(repository.findByMessageId(1, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sendMessage(1, 10, new ChatMessageRequest("Reply", "missing")))
                .isInstanceOf(ChatException.class);

        verify(repository, never()).save(any());
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void sendMessage_notParticipant_shouldThrow() {
        doThrow(new ParticipantException(PARTICIPATION_REQUIRED)).when(helper).ensureLiveAccepted(99, 10);

        assertThatThrownBy(() -> service.sendMessage(99, 10, new ChatMessageRequest("Hello", null)))
                .isInstanceOf(ParticipantException.class);

        verify(helper).ensureLiveAccepted(99, 10);
        verify(repository, never()).save(any());
    }

    @Test
    void sendMessage_nonLiveDebate_shouldThrowDebateNotLive() {
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).ensureLiveAccepted(1, 10);

        assertThatThrownBy(() -> service.sendMessage(1, 10, new ChatMessageRequest("Hello", null)))
                .isInstanceOf(DebateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void editMessage_success_shouldUpdateContent() {
        var now = Instant.now();
        var existingMsg = buildMessageWithCreatedAt("msg-1", 10, now);
        when(repository.findByMessageId(1, "msg-1"))
                .thenReturn(Optional.of(existingMsg))
                .thenReturn(Optional.of(existingMsg));
        doNothing().when(repository).updateMessageContent(eq(1), eq("msg-1"), eq("edited content"), any());
        var response = buildMessageResponseWithContent("msg-1", 10, "edited content");
        when(documentMapper.toChatMessageResponse(existingMsg)).thenReturn(response);

        var result = service.editMessage(1, "msg-1", 10, new ChatMessageEditRequest("edited content"));

        assertThat(result.content()).isEqualTo("edited content");
        assertThat(result.messageId()).isEqualTo("msg-1");
        verify(helper).ensureLiveAccepted(1, 10);
        verify(repository).updateMessageContent(eq(1), eq("msg-1"), eq("edited content"), any());
        verify(wsPublisher).publishToDebate(eq(1), eq("CHAT_MESSAGE_EDITED"), any(ChatMessageResponse.class));
    }

    @Test
    void editMessage_notFound_shouldThrowMessageNotFound() {
        when(repository.findByMessageId(1, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.editMessage(1, "missing", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(ChatException.class);

        verify(repository, never()).updateMessageContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void editMessage_notOwner_shouldThrowNotOwner() {
        var otherMsg = buildMessage("msg-1", 20);
        when(repository.findByMessageId(1, "msg-1")).thenReturn(Optional.of(otherMsg));

        assertThatThrownBy(() -> service.editMessage(1, "msg-1", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(ChatException.class);

        verify(repository, never()).updateMessageContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void editMessage_deletedMessage_shouldThrowMessageNotFound() {
        var deletedMsg = DebateMessageDocument.builder()
                .messageId("msg-1")
                .session(SessionEmbed.builder().debateId(1).build())
                .user(buildUserEmbed(10))
                .content("old")
                .createdAt(Instant.now())
                .deleted(true)
                .build();
        when(repository.findByMessageId(1, "msg-1")).thenReturn(Optional.of(deletedMsg));

        assertThatThrownBy(() -> service.editMessage(1, "msg-1", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(ChatException.class);

        verify(repository, never()).updateMessageContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void editMessage_notParticipant_shouldThrowNotParticipant() {
        doThrow(new ParticipantException(PARTICIPATION_REQUIRED)).when(helper).ensureLiveAccepted(99, 10);

        assertThatThrownBy(() -> service.editMessage(99, "msg-1", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(ParticipantException.class);

        verify(repository, never()).findByMessageId(anyInt(), anyString());
    }

    @Test
    void editMessage_nonLiveDebate_shouldThrowDebateNotLive() {
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).ensureLiveAccepted(1, 10);

        assertThatThrownBy(() -> service.editMessage(
                1, "msg-1", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(DebateException.class);

        verify(repository, never()).findByMessageId(anyInt(), anyString());
    }

    @Test
    void deleteMessage_success_shouldSoftDelete() {
        var existingMsg = buildMessage("msg-1", 10);
        when(repository.findByMessageId(1, "msg-1")).thenReturn(Optional.of(existingMsg));
        doNothing().when(repository).softDeleteMessage(1, "msg-1");

        service.deleteMessage(1, "msg-1", 10);

        verify(helper).ensureLiveAccepted(1, 10);
        verify(repository).findByMessageId(1, "msg-1");
        verify(repository).softDeleteMessage(1, "msg-1");
        verify(wsPublisher).publishToDebate(eq(1), eq("CHAT_MESSAGE_DELETED"), anyMap());
    }

    @Test
    void deleteByAdmin_success_shouldSoftDeleteWithoutWebSocketPublish() {
        var existingMsg = buildMessage("msg-1", 10);
        when(repository.findByMessageId(1, "msg-1")).thenReturn(Optional.of(existingMsg));

        service.deleteByAdmin(1, "msg-1");

        verify(repository).softDeleteMessage(1, "msg-1");
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void deleteMessage_nonLiveDebate_shouldThrowDebateNotLive() {
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).ensureLiveAccepted(1, 10);

        assertThatThrownBy(() -> service.deleteMessage(1, "msg-1", 10))
                .isInstanceOf(DebateException.class);

        verify(repository, never()).softDeleteMessage(anyInt(), anyString());
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void restoreMessage_success_shouldRestoreWithoutWebSocketPublish() {
        var deletedMsg = buildMessage("msg-1", 10);
        deletedMsg.setDeleted(true);
        when(repository.findByMessageId(1, "msg-1")).thenReturn(Optional.of(deletedMsg));

        service.restoreMessage(1, "msg-1");

        verify(repository).restoreMessage(1, "msg-1");
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void deleteMessage_notFound_shouldThrowMessageNotFound() {
        when(repository.findByMessageId(1, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteMessage(1, "missing", 10))
                .isInstanceOf(ChatException.class);

        verify(repository, never()).softDeleteMessage(anyInt(), anyString());
    }

    @Test
    void deleteMessage_notOwner_shouldThrowNotOwner() {
        var otherMsg = buildMessage("msg-1", 20);
        when(repository.findByMessageId(1, "msg-1")).thenReturn(Optional.of(otherMsg));

        assertThatThrownBy(() -> service.deleteMessage(1, "msg-1", 10))
                .isInstanceOf(ChatException.class);

        verify(repository, never()).softDeleteMessage(anyInt(), anyString());
    }

    @Test
    void deleteMessage_notParticipant_shouldThrowNotParticipant() {
        doThrow(new ParticipantException(PARTICIPATION_REQUIRED)).when(helper).ensureLiveAccepted(99, 10);

        assertThatThrownBy(() -> service.deleteMessage(99, "msg-1", 10))
                .isInstanceOf(ParticipantException.class);

        verify(repository, never()).findByMessageId(anyInt(), anyString());
    }

    @Test
    void getMessages_noCursor_shouldReturnRecent() {
        var msg1 = buildMessage("m1", 10);
        var msg2 = buildMessage("m2", 20);
        when(repository.findRecentMessages(1, 101)).thenReturn(List.of(msg1, msg2));
        var resp1 = buildMessageResponse("m1", 10);
        var resp2 = buildMessageResponse("m2", 20);
        when(documentMapper.toChatMessageResponse(msg1)).thenReturn(resp1);
        when(documentMapper.toChatMessageResponse(msg2)).thenReturn(resp2);
        var pageResponse = new ChatPageResponse(List.of(resp1, resp2), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, null, null, 100);

        assertThat(result.messages()).hasSize(2);
        assertThat(result.messages().get(0).messageId()).isEqualTo("m1");
        assertThat(result.messages().get(1).messageId()).isEqualTo("m2");
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
        verify(repository).findRecentMessages(1, 101);
    }

    @Test
    void getMessages_noCursor_hasOlder_shouldIndicateMoreOlderMessages() {
        var messages = new java.util.ArrayList<DebateMessageDocument>();
        for (int i = 0; i < 101; i++) {
            messages.add(buildMessage("m" + i, 10));
        }
        when(repository.findRecentMessages(1, 101)).thenReturn(messages);
        var response = buildMessageResponse("m0", 10);
        when(documentMapper.toChatMessageResponse(any(DebateMessageDocument.class))).thenReturn(response);
        var pageResponse = new ChatPageResponse(List.of(response), true, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(true), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, null, null, 100);

        assertThat(result.hasOlder()).isTrue();
        assertThat(result.hasNewer()).isFalse();
        verify(repository).findRecentMessages(1, 101);
    }

    @Test
    void getMessages_withCursorBefore_shouldReturnOlder() {
        var cursorCreatedAt = Instant.parse("2025-06-01T12:00:00Z");
        var cursorMsg = buildMessageWithCreatedAt("cursor-1", 10, cursorCreatedAt);
        when(repository.findByMessageId(1, "cursor-1")).thenReturn(Optional.of(cursorMsg));
        var olderMsg = buildMessageWithCreatedAt("older-1", 20, Instant.parse("2025-06-01T11:00:00Z"));
        when(repository.findMessagesBefore(1, cursorCreatedAt, 101)).thenReturn(List.of(olderMsg));
        var olderResp = buildMessageResponse("older-1", 20);
        when(documentMapper.toChatMessageResponse(olderMsg)).thenReturn(olderResp);
        var pageResponse = new ChatPageResponse(List.of(olderResp), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, "cursor-1", "BEFORE", 100);

        assertThat(result.messages()).hasSize(1);
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
        verify(repository).findMessagesBefore(1, cursorCreatedAt, 101);
        verify(repository, never()).findMessagesAfter(anyInt(), any(), anyInt());
    }

    @Test
    void getMessages_withCursorAfter_shouldReturnNewer() {
        var cursorCreatedAt = Instant.parse("2025-06-01T12:00:00Z");
        var cursorMsg = buildMessageWithCreatedAt("cursor-1", 10, cursorCreatedAt);
        when(repository.findByMessageId(1, "cursor-1")).thenReturn(Optional.of(cursorMsg));
        var newerMsg = buildMessageWithCreatedAt("newer-1", 20, Instant.parse("2025-06-01T13:00:00Z"));
        when(repository.findMessagesAfter(1, cursorCreatedAt, 101)).thenReturn(List.of(newerMsg));
        var newerResp = buildMessageResponse("newer-1", 20);
        when(documentMapper.toChatMessageResponse(newerMsg)).thenReturn(newerResp);
        var pageResponse = new ChatPageResponse(List.of(newerResp), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, "cursor-1", "AFTER", 100);

        assertThat(result.messages()).hasSize(1);
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
        verify(repository).findMessagesAfter(1, cursorCreatedAt, 101);
        verify(repository, never()).findMessagesBefore(anyInt(), any(), anyInt());
    }

    @Test
    void getMessages_withCursorAfter_hasNewer_shouldIndicateMoreNewerMessages() {
        var cursorCreatedAt = Instant.parse("2025-06-01T12:00:00Z");
        var cursorMsg = buildMessageWithCreatedAt("cursor-1", 10, cursorCreatedAt);
        when(repository.findByMessageId(1, "cursor-1")).thenReturn(Optional.of(cursorMsg));
        var messages = new java.util.ArrayList<DebateMessageDocument>();
        for (int i = 0; i < 101; i++) {
            messages.add(buildMessageWithCreatedAt("newer-" + i, 20, cursorCreatedAt.plusSeconds(1 + i)));
        }
        when(repository.findMessagesAfter(1, cursorCreatedAt, 101)).thenReturn(messages);
        var response = buildMessageResponse("newer-0", 20);
        when(documentMapper.toChatMessageResponse(any(DebateMessageDocument.class))).thenReturn(response);
        var pageResponse = new ChatPageResponse(List.of(response), false, true);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(true))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, "cursor-1", "AFTER", 100);

        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isTrue();
        verify(repository).findMessagesAfter(1, cursorCreatedAt, 101);
    }

    @Test
    void getMessages_withCursorBefore_hasOlder_shouldIndicateMoreOlderMessages() {
        var cursorCreatedAt = Instant.parse("2025-06-01T12:00:00Z");
        var cursorMsg = buildMessageWithCreatedAt("cursor-1", 10, cursorCreatedAt);
        when(repository.findByMessageId(1, "cursor-1")).thenReturn(Optional.of(cursorMsg));
        var messages = new java.util.ArrayList<DebateMessageDocument>();
        for (int i = 0; i < 101; i++) {
            messages.add(buildMessageWithCreatedAt("older-" + i, 20, cursorCreatedAt.minusSeconds(1 + i)));
        }
        when(repository.findMessagesBefore(1, cursorCreatedAt, 101)).thenReturn(messages);
        var response = buildMessageResponse("older-0", 20);
        when(documentMapper.toChatMessageResponse(any(DebateMessageDocument.class))).thenReturn(response);
        var pageResponse = new ChatPageResponse(List.of(response), true, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(true), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, "cursor-1", "BEFORE", 100);

        assertThat(result.hasOlder()).isTrue();
        assertThat(result.hasNewer()).isFalse();
        verify(repository).findMessagesBefore(1, cursorCreatedAt, 101);
    }

    @Test
    void getMessages_cursorNotFound_shouldThrowMessageNotFound() {
        when(repository.findByMessageId(1, "missing-cursor")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMessages(1, 10, "missing-cursor", "BEFORE", 100))
                .isInstanceOf(ChatException.class);

        verify(repository, never()).findMessagesBefore(anyInt(), any(), anyInt());
    }

    @Test
    void getMessages_accessDenied_shouldThrow() {
        doThrow(new DebateException(DEBATE_ACCESS_FORBIDDEN)).when(helper).ensureReadAccess(99, 10);

        assertThatThrownBy(() -> service.getMessages(99, 10, null, null, 100))
                .isInstanceOf(DebateException.class);

        verify(repository, never()).findRecentMessages(anyInt(), anyInt());
    }

    @Test
    void getMessages_zeroLimit_shouldCapToMinimumOne() {
        var msg1 = buildMessage("m1", 10);
        when(repository.findRecentMessages(1, 2)).thenReturn(List.of(msg1));
        var resp1 = buildMessageResponse("m1", 10);
        when(documentMapper.toChatMessageResponse(msg1)).thenReturn(resp1);
        var pageResponse = new ChatPageResponse(List.of(resp1), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, null, null, 0);

        assertThat(result.messages()).hasSize(1);
        verify(repository).findRecentMessages(1, 2);
    }

    @Test
    void getMessages_excessiveLimit_shouldCapToMaximum100() {
        var msg1 = buildMessage("m1", 10);
        when(repository.findRecentMessages(1, 101)).thenReturn(List.of(msg1));
        var resp1 = buildMessageResponse("m1", 10);
        when(documentMapper.toChatMessageResponse(msg1)).thenReturn(resp1);
        var pageResponse = new ChatPageResponse(List.of(resp1), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, null, null, 500);

        assertThat(result.messages()).hasSize(1);
        verify(repository).findRecentMessages(1, 101);
    }

    @Test
    void getMessages_nullDirection_shouldDefaultToBefore() {
        var cursorCreatedAt = Instant.parse("2025-06-01T12:00:00Z");
        var cursorMsg = buildMessageWithCreatedAt("cursor-1", 10, cursorCreatedAt);
        when(repository.findByMessageId(1, "cursor-1")).thenReturn(Optional.of(cursorMsg));
        var olderMsg = buildMessageWithCreatedAt("older-1", 20, Instant.parse("2025-06-01T11:00:00Z"));
        when(repository.findMessagesBefore(1, cursorCreatedAt, 101)).thenReturn(List.of(olderMsg));
        var olderResp = buildMessageResponse("older-1", 20);
        when(documentMapper.toChatMessageResponse(olderMsg)).thenReturn(olderResp);
        var pageResponse = new ChatPageResponse(List.of(olderResp), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = service.getMessages(1, 10, "cursor-1", null, 100);

        assertThat(result.messages()).hasSize(1);
        verify(repository).findMessagesBefore(1, cursorCreatedAt, 101);
        verify(repository, never()).findMessagesAfter(anyInt(), any(), anyInt());
    }
}
