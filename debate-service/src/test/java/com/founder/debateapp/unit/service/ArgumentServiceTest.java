package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateArgumentDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse.UserInfo;
import com.founder.debateapp.exception.error.debate.ArgumentNotFoundException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.NotOwnerException;
import com.founder.debateapp.exception.error.debate.ObserverNotAllowedException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateArgumentMongoRepository;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArgumentServiceTest {

    @Mock
    private DebateArgumentMongoRepository argumentRepository;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private DebateDocumentHelper helper;

    @InjectMocks
    private ArgumentService service;

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder()
                .userId(userId)
                .firstName("Test")
                .lastName("User")
                .userName("testuser")
                .profilePictureId("pp-1")
                .build();
    }

    private ParticipantItem buildParticipant(Integer participantId, String side) {
        return ParticipantItem.builder()
                .participantId(participantId)
                .side(side)
                .user(buildUserEmbed(10))
                .role("PARTICIPANT")
                .status("ACCEPTED")
                .build();
    }

    private DebateArgumentDocument buildArgumentDoc(String argumentId, Integer userId, String content) {
        return DebateArgumentDocument.builder()
                .argumentId(argumentId)
                .user(buildUserEmbed(userId))
                .content(content)
                .side("FOR")
                .participantId(100)
                .createdAt(Instant.now())
                .build();
    }

    private ArgumentResponse buildArgumentResponse(String argumentId) {
        return ArgumentResponse.builder()
                .argumentId(argumentId)
                .participantId(100)
                .user(new UserInfo(10, "Test", "User", "testuser", "pp-1"))
                .side("FOR")
                .content("content")
                .createdAt(Instant.now())
                .updatedAt(null)
                .reactionCounts(Map.of())
                .build();
    }

    @Test
    void addArgument_success_shouldCreateAndSave() {
        var participant = buildParticipant(100, "FOR");
        var userEmbed = buildUserEmbed(10);
        var request = new ArgumentCreateRequest("valid content");

        when(helper.requireSideParticipant(1, 10)).thenReturn(participant);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class)))
                .thenReturn(buildArgumentResponse("arg-uuid"));

        var result = service.addArgument(1, 10, request);

        assertThat(result.argumentId()).isEqualTo("arg-uuid");
        verify(helper).requireLive(1);
        verify(helper).requireSideParticipant(1, 10);
        verify(helper).resolveUserEmbed(10);
        verify(argumentRepository).save(any(DebateArgumentDocument.class));
    }

    @Test
    void addArgument_observer_shouldThrowObserverNotAllowed() {
        when(helper.requireSideParticipant(1, 10)).thenThrow(new ObserverNotAllowedException());

        assertThatThrownBy(() -> service.addArgument(1, 10, new ArgumentCreateRequest("content")))
                .isInstanceOf(ObserverNotAllowedException.class);

        verify(helper).requireLive(1);
        verify(argumentRepository, never()).save(any());
    }

    @Test
    void addArgument_debateNotLive_shouldThrowDebateNotLive() {
        doThrow(new DebateNotLiveException()).when(helper).requireLive(1);

        assertThatThrownBy(() -> service.addArgument(1, 10, new ArgumentCreateRequest("content")))
                .isInstanceOf(DebateNotLiveException.class);

        verify(helper, never()).requireSideParticipant(anyInt(), anyInt());
        verify(argumentRepository, never()).save(any());
    }

    @Test
    void updateArgument_success_shouldUpdateContent() {
        var doc = buildArgumentDoc("arg-1", 10, "old content");
        var updatedDoc = buildArgumentDoc("arg-1", 10, "new content");
        var response = buildArgumentResponse("arg-1");

        when(helper.requireSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(updatedDoc));
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class))).thenReturn(response);

        var result = service.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new content"));

        assertThat(result).isEqualTo(response);
        verify(helper).requireLive(1);
        verify(argumentRepository).updateArgumentContent(eq(1), eq("arg-1"), eq("new content"), any(Instant.class));
    }

    @Test
    void updateArgument_notOwner_shouldThrowNotOwner() {
        var doc = buildArgumentDoc("arg-1", 20, "content");

        when(helper.requireSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new content")))
                .isInstanceOf(NotOwnerException.class);

        verify(argumentRepository, never()).updateArgumentContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void updateArgument_notFound_shouldThrowArgumentNotFound() {
        when(helper.requireSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new content")))
                .isInstanceOf(ArgumentNotFoundException.class);

        verify(argumentRepository, never()).updateArgumentContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void deleteArgument_success_shouldSoftDelete() {
        var doc = buildArgumentDoc("arg-1", 10, "content");

        when(helper.requireSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        service.deleteArgument(1, "arg-1", 10);

        verify(helper).requireLive(1);
        verify(argumentRepository).softDeleteArgument(1, "arg-1");
    }

    @Test
    void deleteArgument_notOwner_shouldThrowNotOwner() {
        var doc = buildArgumentDoc("arg-1", 20, "content");

        when(helper.requireSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.deleteArgument(1, "arg-1", 10))
                .isInstanceOf(NotOwnerException.class);

        verify(argumentRepository, never()).softDeleteArgument(anyInt(), anyString());
    }

    @Test
    void findRecentArguments_shouldDelegateToRepository() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        var doc2 = buildArgumentDoc("arg-2", 10, "content2");
        when(argumentRepository.findRecentArguments(1, 10)).thenReturn(List.of(doc1, doc2));

        var result = service.findRecentArguments(1, 10);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getArgumentId()).isEqualTo("arg-1");
        verify(argumentRepository).findRecentArguments(1, 10);
    }

    @Test
    void findArgumentsBefore_shouldDelegateToRepository() {
        var cursor = Instant.now();
        var doc = buildArgumentDoc("arg-1", 10, "older");
        when(argumentRepository.findArgumentsBefore(eq(1), eq(cursor), eq(10))).thenReturn(List.of(doc));

        var result = service.findArgumentsBefore(1, cursor, 10);

        assertThat(result).hasSize(1);
        verify(argumentRepository).findArgumentsBefore(1, cursor, 10);
    }

    @Test
    void findArgumentsAfter_shouldDelegateToRepository() {
        var cursor = Instant.now();
        var doc = buildArgumentDoc("arg-1", 10, "newer");
        when(argumentRepository.findArgumentsAfter(eq(1), eq(cursor), eq(10))).thenReturn(List.of(doc));

        var result = service.findArgumentsAfter(1, cursor, 10);

        assertThat(result).hasSize(1);
        verify(argumentRepository).findArgumentsAfter(1, cursor, 10);
    }

    @Test
    void findByArgumentIdOrThrow_found_shouldReturnDoc() {
        var doc = buildArgumentDoc("arg-1", 10, "content");
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        var result = service.findByArgumentIdOrThrow(1, "arg-1");

        assertThat(result).isEqualTo(doc);
    }

    @Test
    void findByArgumentIdOrThrow_notFound_shouldThrowArgumentNotFound() {
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findByArgumentIdOrThrow(1, "arg-1"))
                .isInstanceOf(ArgumentNotFoundException.class);
    }
}
