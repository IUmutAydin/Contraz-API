package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.embed.MessageItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.ChatPageResponse;
import com.founder.debateapp.exception.error.debate.MessageNotFoundException;
import com.founder.debateapp.exception.error.debate.NotOwnerException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateChatMongoRepository;
import com.founder.debateapp.service.document.ChatService;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ChatServiceTest {

    @Mock private DebateChatMongoRepository repository;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateDocumentHelper helper;

    @InjectMocks private ChatService chatService;

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder().userId(userId).firstName("John").lastName("Doe").userName("johndoe").build();
    }

    private MessageItem buildMessage(String msgId, Integer userId) {
        return MessageItem.builder().messageId(msgId)
                .user(buildUserEmbed(userId)).content("Hello world").createdAt(Instant.now())
                .deleted(false).build();
    }

    private ChatMessageResponse buildMessageResponse(String msgId, Integer userId) {
        return new ChatMessageResponse(msgId,
                new ChatMessageResponse.UserInfo(userId, "John", "Doe", "johndoe"),
                "Hello world", null, Instant.now(), null, false);
    }

    @Test
    void sendMessage_publicDebate_shouldSendAndReturn() {
        var userEmbed = buildUserEmbed(10);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        when(repository.findByDebateId(1)).thenReturn(Optional.empty());
        when(repository.save(any(DebateChatDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = buildMessageResponse("msg-1", 10);
        when(documentMapper.toChatMessageResponse(any(MessageItem.class))).thenReturn(response);

        var result = chatService.sendMessage(1, 10, new ChatMessageRequest("Hello world", null));

        assertThat(result).isNotNull();
        assertThat(result.content()).isEqualTo("Hello world");
        assertThat(result.user().userId()).isEqualTo(10);
        verify(repository, times(2)).save(any(DebateChatDocument.class));
    }

    @Test
    void sendMessage_debateNotFound_shouldThrowDebateNotFound() {
        doThrow(new com.founder.debateapp.exception.error.debate.DebateAccessDeniedException())
                .when(helper).requireAcceptedForRead(99, 10);

        assertThatThrownBy(() -> chatService.sendMessage(99, 10, new ChatMessageRequest("Hello world", null)))
                .isInstanceOf(com.founder.debateapp.exception.error.debate.DebateAccessDeniedException.class);
    }

    @Test
    void editMessage_ownerEdits_shouldUpdateAndReturn() {
        var sessionDoc = DebateChatDocument.builder()
                .session(SessionEmbed.builder().debateId(1).build())
                .build();
        when(repository.findByDebateId(1)).thenReturn(Optional.of(sessionDoc));
        var existingMsg = buildMessage("msg-1", 10);
        when(repository.findMessageById(1, "msg-1")).thenReturn(Optional.of(existingMsg));
        doNothing().when(repository).updateMessageContent(eq(1), eq("msg-1"), eq("edited content"), any());
        var updatedMsg = MessageItem.builder().messageId("msg-1")
                .user(buildUserEmbed(10)).content("edited content")
                .createdAt(existingMsg.getCreatedAt()).deleted(false).build();
        updatedMsg.setEditedAt(Instant.now());
        when(repository.findMessageById(1, "msg-1")).thenReturn(Optional.of(updatedMsg));
        var response = new ChatMessageResponse("msg-1",
                new ChatMessageResponse.UserInfo(10, "John", "Doe", "johndoe"),
                "edited content", null, existingMsg.getCreatedAt(), Instant.now(), false);
        when(documentMapper.toChatMessageResponse(updatedMsg)).thenReturn(response);

        var result = chatService.editMessage(1, "msg-1", 10, new ChatMessageEditRequest("edited content"));

        assertThat(result.content()).isEqualTo("edited content");
        verify(repository).updateMessageContent(eq(1), eq("msg-1"), eq("edited content"), any());
    }

    @Test
    void editMessage_notOwner_shouldThrowNotOwner() {
        var otherMsg = buildMessage("msg-1", 20);
        when(repository.findMessageById(1, "msg-1")).thenReturn(Optional.of(otherMsg));

        assertThatThrownBy(() -> chatService.editMessage(1, "msg-1", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(NotOwnerException.class);

        verify(repository, never()).updateMessageContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void editMessage_deletedMessage_shouldThrowMessageNotFound() {
        var deletedMsg = MessageItem.builder().messageId("msg-1")
                .user(buildUserEmbed(10)).content("old").createdAt(Instant.now()).deleted(true).build();
        when(repository.findMessageById(1, "msg-1")).thenReturn(Optional.of(deletedMsg));

        assertThatThrownBy(() -> chatService.editMessage(1, "msg-1", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(MessageNotFoundException.class);

        verify(repository, never()).updateMessageContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void editMessage_messageNotFound_shouldThrowMessageNotFound() {
        when(repository.findMessageById(1, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> chatService.editMessage(1, "missing", 10, new ChatMessageEditRequest("edited")))
                .isInstanceOf(MessageNotFoundException.class);

        verify(repository, never()).updateMessageContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void deleteMessage_ownerDeletes_shouldMarkDeleted() {
        var existingMsg = buildMessage("msg-1", 10);
        when(repository.findMessageById(1, "msg-1")).thenReturn(Optional.of(existingMsg));
        doNothing().when(repository).softDeleteMessage(1, "msg-1");

        chatService.deleteMessage(1, "msg-1", 10);

        verify(repository).softDeleteMessage(1, "msg-1");
    }

    @Test
    void deleteMessage_notOwner_shouldThrowNotOwner() {
        var otherMsg = buildMessage("msg-1", 20);
        when(repository.findMessageById(1, "msg-1")).thenReturn(Optional.of(otherMsg));

        assertThatThrownBy(() -> chatService.deleteMessage(1, "msg-1", 10))
                .isInstanceOf(NotOwnerException.class);

        verify(repository, never()).softDeleteMessage(anyInt(), anyString());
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

        var result = chatService.getMessages(1, 10, null, null, 100);

        assertThat(result.messages()).hasSize(2);
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
    }

    @Test
    void getMessages_withCursorAfter_shouldReturnNewer() {
        var cursor = buildMessage("cursor-1", 10);
        when(repository.findMessageById(1, "cursor-1")).thenReturn(Optional.of(cursor));
        var newerMsg = buildMessage("newer-1", 20);
        when(repository.findMessagesAfter(1, cursor.getCreatedAt(), 101)).thenReturn(List.of(newerMsg));
        var resp = buildMessageResponse("newer-1", 20);
        when(documentMapper.toChatMessageResponse(newerMsg)).thenReturn(resp);
        var pageResponse = new ChatPageResponse(List.of(resp), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = chatService.getMessages(1, 10, "cursor-1", "AFTER", 100);

        assertThat(result.messages()).hasSize(1);
    }
}
