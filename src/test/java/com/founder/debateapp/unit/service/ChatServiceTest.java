package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.MessageItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.ChatPageResponse;
import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
import com.founder.debateapp.exception.error.debate.MessageNotFoundException;
import com.founder.debateapp.exception.error.debate.NotOwnerException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateChatMongoRepository;
import com.founder.debateapp.service.document.debate.ChatService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.SessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private DebateChatMongoRepository repository;

    @Mock
    private SessionService sessionService;

    @Mock
    private ParticipantDocumentService participantDocumentService;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private ChatService chatService;

    private static final Integer DEBATE_ID = 1;
    private static final Integer USER_ID = 10;
    private static final Integer OTHER_USER_ID = 20;
    private static final String MESSAGE_ID = "msg-123";

    private DebateSessionDocument publicSession() {
        return DebateSessionDocument.builder()
                .debateId(DEBATE_ID)
                .visibility("PUBLIC")
                .build();
    }

    private DebateSessionDocument privateSession() {
        return DebateSessionDocument.builder()
                .debateId(DEBATE_ID)
                .visibility("PRIVATE")
                .build();
    }

    private DebateSessionDocument inviteOnlySession() {
        return DebateSessionDocument.builder()
                .debateId(DEBATE_ID)
                .visibility("INVITE_ONLY")
                .build();
    }

    private com.founder.debateapp.entity.user.User user() {
        var user = new com.founder.debateapp.entity.user.User();
        user.setId(USER_ID);
        return user;
    }

    private com.founder.debateapp.entity.user.User otherUser() {
        var user = new com.founder.debateapp.entity.user.User();
        user.setId(OTHER_USER_ID);
        return user;
    }

    private UserEmbed userEmbed() {
        return UserEmbed.builder().userId(USER_ID).firstName("John").lastName("Doe").userName("johndoe").build();
    }

    private UserEmbed otherUserEmbed() {
        return UserEmbed.builder().userId(OTHER_USER_ID).firstName("Jane").lastName("Doe").userName("janedoe").build();
    }

    private MessageItem messageItem() {
        return MessageItem.builder()
                .messageId(MESSAGE_ID)
                .user(userEmbed())
                .content("Hello")
                .createdAt(Instant.now())
                .deleted(false)
                .build();
    }

    private DebateChatDocument chatDocument() {
        return DebateChatDocument.builder()
                .id("doc-1")
                .session(com.founder.debateapp.document.debate.embed.SessionEmbed.builder().debateId(DEBATE_ID).build())
                .messages(new ArrayList<>(List.of(messageItem())))
                .build();
    }

    private ChatMessageResponse messageResponse() {
        return new ChatMessageResponse(MESSAGE_ID, USER_ID, "John", "Doe", "johndoe", "Hello", null, Instant.now(), null, false);
    }

    @Test
    void sendMessage_publicDebate_shouldSend() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(publicSession());
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(chatDocument()));
        when(repository.save(any(DebateChatDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        when(documentMapper.toUserEmbed(any())).thenReturn(userEmbed());
        when(documentMapper.toChatMessageResponse(any(MessageItem.class))).thenReturn(messageResponse());

        var request = new ChatMessageRequest("Hello world", null);
        var result = chatService.sendMessage(DEBATE_ID, user(), request);

        assertThat(result).isNotNull();
        assertThat(result.messageId()).isEqualTo(MESSAGE_ID);
        verify(repository).save(any(DebateChatDocument.class));
    }

    @Test
    void sendMessage_privateDebate_notParticipant_shouldThrow() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(privateSession());
        when(participantDocumentService.isParticipant(DEBATE_ID, USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> chatService.sendMessage(DEBATE_ID, user(), new ChatMessageRequest("Hi", null)))
                .isInstanceOf(DebateAccessDeniedException.class);
    }

    @Test
    void sendMessage_inviteOnlyDebate_notInvited_shouldThrow() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(inviteOnlySession());
        when(participantDocumentService.isInvited(DEBATE_ID, USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> chatService.sendMessage(DEBATE_ID, user(), new ChatMessageRequest("Hi", null)))
                .isInstanceOf(DebateAccessDeniedException.class);
    }

    @Test
    void editMessage_owner_shouldEdit() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(publicSession());

        var originalMsg = messageItem();
        var editedMsg = MessageItem.builder()
                .messageId(MESSAGE_ID)
                .user(userEmbed())
                .content("Updated")
                .createdAt(originalMsg.getCreatedAt())
                .editedAt(Instant.now())
                .deleted(false)
                .build();

        when(repository.findMessageById(DEBATE_ID, MESSAGE_ID))
                .thenReturn(Optional.of(originalMsg))
                .thenReturn(Optional.of(editedMsg));
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(chatDocument()));
        when(repository.save(any(DebateChatDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        var expectedResponse = new ChatMessageResponse(MESSAGE_ID, USER_ID, "John", "Doe", "johndoe", "Updated", null, editedMsg.getCreatedAt(), editedMsg.getEditedAt(), false);
        when(documentMapper.toChatMessageResponse(editedMsg)).thenReturn(expectedResponse);

        var result = chatService.editMessage(DEBATE_ID, MESSAGE_ID, user(), new ChatMessageEditRequest("Updated"));

        assertThat(result.content()).isEqualTo("Updated");
        verify(repository).save(any(DebateChatDocument.class));
    }

    @Test
    void editMessage_notOwner_shouldThrow() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(publicSession());

        var otherUserMsg = MessageItem.builder()
                .messageId(MESSAGE_ID)
                .user(otherUserEmbed())
                .content("Hello")
                .createdAt(Instant.now())
                .deleted(false)
                .build();
        when(repository.findMessageById(DEBATE_ID, MESSAGE_ID)).thenReturn(Optional.of(otherUserMsg));

        assertThatThrownBy(() -> chatService.editMessage(DEBATE_ID, MESSAGE_ID, user(), new ChatMessageEditRequest("Hack")))
                .isInstanceOf(NotOwnerException.class);
    }

    @Test
    void editMessage_deletedMessage_shouldThrow() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(publicSession());

        var deletedMsg = MessageItem.builder()
                .messageId(MESSAGE_ID)
                .user(userEmbed())
                .content(null)
                .createdAt(Instant.now())
                .deleted(true)
                .build();
        when(repository.findMessageById(DEBATE_ID, MESSAGE_ID)).thenReturn(Optional.of(deletedMsg));

        assertThatThrownBy(() -> chatService.editMessage(DEBATE_ID, MESSAGE_ID, user(), new ChatMessageEditRequest("Updated")))
                .isInstanceOf(MessageNotFoundException.class);
    }

    @Test
    void editMessage_notFound_shouldThrow() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(publicSession());
        when(repository.findMessageById(DEBATE_ID, MESSAGE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> chatService.editMessage(DEBATE_ID, MESSAGE_ID, user(), new ChatMessageEditRequest("Updated")))
                .isInstanceOf(MessageNotFoundException.class);
    }

    @Test
    void deleteMessage_owner_shouldDelete() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(publicSession());
        when(repository.findMessageById(DEBATE_ID, MESSAGE_ID)).thenReturn(Optional.of(messageItem()));
        when(repository.findByDebateId(DEBATE_ID)).thenReturn(Optional.of(chatDocument()));
        when(repository.save(any(DebateChatDocument.class))).thenAnswer(inv -> inv.getArgument(0));

        chatService.deleteMessage(DEBATE_ID, MESSAGE_ID, user());

        verify(repository).save(any(DebateChatDocument.class));
    }

    @Test
    void deleteMessage_notOwner_shouldThrow() {
        when(sessionService.findByDebateIdOrThrow(DEBATE_ID)).thenReturn(publicSession());

        var otherUserMsg = MessageItem.builder()
                .messageId(MESSAGE_ID)
                .user(otherUserEmbed())
                .content("Hello")
                .createdAt(Instant.now())
                .deleted(false)
                .build();
        when(repository.findMessageById(DEBATE_ID, MESSAGE_ID)).thenReturn(Optional.of(otherUserMsg));

        assertThatThrownBy(() -> chatService.deleteMessage(DEBATE_ID, MESSAGE_ID, user()))
                .isInstanceOf(NotOwnerException.class);
    }

    @Test
    void getMessages_noCursor_shouldReturnRecent() {
        var msg1 = MessageItem.builder().messageId("m1").user(userEmbed()).content("A").createdAt(Instant.now().minusSeconds(60)).deleted(false).build();
        var msg2 = MessageItem.builder().messageId("m2").user(userEmbed()).content("B").createdAt(Instant.now()).deleted(false).build();
        List<MessageItem> messages = List.of(msg1, msg2);

        when(repository.findRecentMessages(eq(DEBATE_ID), eq(3))).thenReturn(messages);
        when(documentMapper.toChatMessageResponse(msg1)).thenReturn(new ChatMessageResponse("m1", USER_ID, "John", "Doe", "johndoe", "A", null, msg1.getCreatedAt(), null, false));
        when(documentMapper.toChatMessageResponse(msg2)).thenReturn(new ChatMessageResponse("m2", USER_ID, "John", "Doe", "johndoe", "B", null, msg2.getCreatedAt(), null, false));

        var expected = new ChatPageResponse(List.of(), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        var result = chatService.getMessages(DEBATE_ID, null, null, 2);

        assertThat(result).isSameAs(expected);
        verify(repository).findRecentMessages(DEBATE_ID, 3);
    }

    @Test
    void getMessages_withCursorBefore_shouldReturnOlder() {
        var cursorTime = Instant.now();
        var cursorMsg = MessageItem.builder().messageId("cursor").user(userEmbed()).content("cursor").createdAt(cursorTime).deleted(false).build();

        var msg1 = MessageItem.builder().messageId("m1").user(userEmbed()).content("A").createdAt(cursorTime.minusSeconds(120)).deleted(false).build();
        var msg2 = MessageItem.builder().messageId("m2").user(userEmbed()).content("B").createdAt(cursorTime.minusSeconds(60)).deleted(false).build();
        List<MessageItem> messages = List.of(msg1, msg2);

        when(repository.findMessageById(DEBATE_ID, "cursor")).thenReturn(Optional.of(cursorMsg));
        when(repository.findMessagesBefore(eq(DEBATE_ID), eq(cursorTime), eq(3))).thenReturn(messages);
        when(documentMapper.toChatMessageResponse(msg1)).thenReturn(new ChatMessageResponse("m1", USER_ID, "John", "Doe", "johndoe", "A", null, msg1.getCreatedAt(), null, false));
        when(documentMapper.toChatMessageResponse(msg2)).thenReturn(new ChatMessageResponse("m2", USER_ID, "John", "Doe", "johndoe", "B", null, msg2.getCreatedAt(), null, false));

        var expected = new ChatPageResponse(List.of(), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        var result = chatService.getMessages(DEBATE_ID, "cursor", "BEFORE", 2);

        assertThat(result).isSameAs(expected);
        verify(repository).findMessagesBefore(DEBATE_ID, cursorTime, 3);
    }

    @Test
    void getMessages_withCursorAfter_shouldReturnNewer() {
        var cursorTime = Instant.now();
        var cursorMsg = MessageItem.builder().messageId("cursor").user(userEmbed()).content("cursor").createdAt(cursorTime).deleted(false).build();

        var msg1 = MessageItem.builder().messageId("m1").user(userEmbed()).content("A").createdAt(cursorTime.plusSeconds(60)).deleted(false).build();
        var msg2 = MessageItem.builder().messageId("m2").user(userEmbed()).content("B").createdAt(cursorTime.plusSeconds(120)).deleted(false).build();
        List<MessageItem> messages = List.of(msg1, msg2);

        when(repository.findMessageById(DEBATE_ID, "cursor")).thenReturn(Optional.of(cursorMsg));
        when(repository.findMessagesAfter(eq(DEBATE_ID), eq(cursorTime), eq(3))).thenReturn(messages);
        when(documentMapper.toChatMessageResponse(msg1)).thenReturn(new ChatMessageResponse("m1", USER_ID, "John", "Doe", "johndoe", "A", null, msg1.getCreatedAt(), null, false));
        when(documentMapper.toChatMessageResponse(msg2)).thenReturn(new ChatMessageResponse("m2", USER_ID, "John", "Doe", "johndoe", "B", null, msg2.getCreatedAt(), null, false));

        var expected = new ChatPageResponse(List.of(), false, false);
        when(documentMapper.toChatPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        var result = chatService.getMessages(DEBATE_ID, "cursor", "AFTER", 2);

        assertThat(result).isSameAs(expected);
        verify(repository).findMessagesAfter(DEBATE_ID, cursorTime, 3);
    }
}
