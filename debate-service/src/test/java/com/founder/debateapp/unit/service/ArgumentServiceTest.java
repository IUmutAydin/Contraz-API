package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ArgumentItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.exception.error.debate.ArgumentNotFoundException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.NotOwnerException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.document.debate.ArgumentService;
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
class ArgumentServiceTest {

    @Mock private DebateActionMongoRepository repository;
    @Mock private SessionService sessionService;
    @Mock private ParticipantDocumentService participantDocumentService;
    @Mock private DocumentMapper documentMapper;
    @Mock private MongoUserProfileRepository userProfileRepository;

    @InjectMocks private ArgumentService argumentService;

    private DebateSessionDocument buildLiveSession() {
        return DebateSessionDocument.builder().debateId(1).status("LIVE").visibility("PUBLIC").build();
    }

    private DebateSessionDocument buildDraftSession() {
        return DebateSessionDocument.builder().debateId(1).status("DRAFT").visibility("PUBLIC").build();
    }

    private ParticipantItem buildAcceptedParticipant() {
        return ParticipantItem.builder().participantId(100).side("FOR").role("PARTICIPANT").status("ACCEPTED").build();
    }

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder().userId(userId).firstName("John").lastName("Doe").userName("johndoe").build();
    }

    private UserProfileDocument buildUserProfile(Integer userId) {
        return UserProfileDocument.builder().userId(userId).firstName("John").lastName("Doe")
                .userName("johndoe").email("john@test.com").enabled(true).deleted(false).build();
    }

    private ArgumentItem buildArgument(String argId, Integer userId) {
        return ArgumentItem.builder().argumentId(argId).participantId(100)
                .user(buildUserEmbed(userId)).side("FOR").content("Test argument").createdAt(Instant.now()).build();
    }

    private ArgumentResponse buildArgumentResponse(String argId, Integer userId, String content) {
        return new ArgumentResponse(argId, 100, userId, "John", "Doe", "johndoe", "FOR", content, null, Instant.now(), null);
    }

    @Test
    void addArgument_sessionLiveAndAcceptedParticipant_shouldCreateAndReturnArgument() {
        var session = buildLiveSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        var participant = buildAcceptedParticipant();
        when(participantDocumentService.requireAcceptedParticipant(1, 10)).thenReturn(participant);
        var profile = buildUserProfile(10);
        when(userProfileRepository.findByUserId(10)).thenReturn(Optional.of(profile));
        var userEmbed = buildUserEmbed(10);
        when(documentMapper.toUserEmbed(profile)).thenReturn(userEmbed);
        when(repository.findByDebateId(1)).thenReturn(Optional.empty());
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = buildArgumentResponse("any", 10, "My argument");
        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenReturn(response);

        var result = argumentService.addArgument(1, 10, new ArgumentCreateRequest("My argument", null));

        assertThat(result).isNotNull();
        assertThat(result.content()).isEqualTo("My argument");
        assertThat(result.userId()).isEqualTo(10);
        verify(repository, times(2)).save(any(DebateActionDocument.class));
    }

    @Test
    void addArgument_profileNotFound_shouldUseMinimalUserEmbed() {
        var session = buildLiveSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        var participant = buildAcceptedParticipant();
        when(participantDocumentService.requireAcceptedParticipant(1, 10)).thenReturn(participant);
        when(userProfileRepository.findByUserId(10)).thenReturn(Optional.empty());
        when(repository.findByDebateId(1)).thenReturn(Optional.empty());
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = buildArgumentResponse("any", 10, "content without profile");
        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenReturn(response);

        var result = argumentService.addArgument(1, 10, new ArgumentCreateRequest("content without profile", null));

        assertThat(result).isNotNull();
        assertThat(result.userId()).isEqualTo(10);
        verify(documentMapper, never()).toUserEmbed(any());
    }

    @Test
    void addArgument_debateNotLive_shouldThrowDebateNotLive() {
        var session = buildDraftSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);

        assertThatThrownBy(() -> argumentService.addArgument(1, 10, new ArgumentCreateRequest("content", null)))
                .isInstanceOf(DebateNotLiveException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addArgument_notAcceptedParticipant_shouldThrowNotParticipant() {
        var session = buildLiveSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(participantDocumentService.requireAcceptedParticipant(1, 10)).thenThrow(new NotParticipantException());

        assertThatThrownBy(() -> argumentService.addArgument(1, 10, new ArgumentCreateRequest("content", null)))
                .isInstanceOf(NotParticipantException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateArgument_ownerUpdatesContent_shouldUpdateAndReturn() {
        var session = buildLiveSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        var existingArg = buildArgument("arg-1", 10);
        when(repository.findArgumentById(1, "arg-1")).thenReturn(Optional.of(existingArg));
        var doc = DebateActionDocument.builder()
                .session(SessionEmbed.builder().debateId(1).build())
                .arguments(new ArrayList<>(List.of(existingArg))).build();
        when(repository.findByDebateId(1)).thenReturn(Optional.of(doc));
        when(repository.save(any(DebateActionDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        var response = new ArgumentResponse("arg-1", 100, 10, "John", "Doe", "johndoe", "FOR", "updated content", "http://new.url", existingArg.getCreatedAt(), Instant.now());
        when(documentMapper.toArgumentResponse(any(ArgumentItem.class))).thenReturn(response);

        var result = argumentService.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("updated content", "http://new.url"));

        assertThat(result.content()).isEqualTo("updated content");
        assertThat(result.mediaUrl()).isEqualTo("http://new.url");
        verify(repository).save(any(DebateActionDocument.class));
    }

    @Test
    void updateArgument_notOwner_shouldThrowNotOwner() {
        var session = buildLiveSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        var otherArg = buildArgument("arg-1", 20);
        when(repository.findArgumentById(1, "arg-1")).thenReturn(Optional.of(otherArg));

        assertThatThrownBy(() -> argumentService.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new", null)))
                .isInstanceOf(NotOwnerException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateArgument_argumentNotFound_shouldThrowArgumentNotFound() {
        var session = buildLiveSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);
        when(repository.findArgumentById(1, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> argumentService.updateArgument(1, "missing", 10, new ArgumentUpdateRequest("new", null)))
                .isInstanceOf(ArgumentNotFoundException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateArgument_debateNotLive_shouldThrowDebateNotLive() {
        var session = buildDraftSession();
        when(sessionService.findByDebateIdOrThrow(1)).thenReturn(session);

        assertThatThrownBy(() -> argumentService.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new", null)))
                .isInstanceOf(DebateNotLiveException.class);
    }

    @Test
    void getArguments_noCursor_shouldReturnRecent() {
        var arg1 = buildArgument("a1", 10);
        var arg2 = buildArgument("a2", 20);
        when(repository.findRecentArguments(1, 101)).thenReturn(List.of(arg1, arg2));
        var resp1 = buildArgumentResponse("a1", 10, "c1");
        var resp2 = buildArgumentResponse("a2", 20, "c2");
        when(documentMapper.toArgumentResponse(arg1)).thenReturn(resp1);
        when(documentMapper.toArgumentResponse(arg2)).thenReturn(resp2);
        var pageResponse = new ArgumentPageResponse(List.of(resp1, resp2), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = argumentService.getArguments(1, null, null, 100);

        assertThat(result.arguments()).hasSize(2);
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
    }

    @Test
    void getArguments_withCursorBefore_shouldReturnOlder() {
        var cursor = buildArgument("cursor-1", 10);
        when(repository.findArgumentById(1, "cursor-1")).thenReturn(Optional.of(cursor));
        var olderArg = buildArgument("older-1", 20);
        when(repository.findArgumentsBefore(1, cursor.getCreatedAt(), 101)).thenReturn(List.of(olderArg));
        var olderResp = buildArgumentResponse("older-1", 20, "older content");
        when(documentMapper.toArgumentResponse(olderArg)).thenReturn(olderResp);
        var pageResponse = new ArgumentPageResponse(List.of(olderResp), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(pageResponse);

        var result = argumentService.getArguments(1, "cursor-1", "BEFORE", 100);

        assertThat(result.arguments()).hasSize(1);
    }

    @Test
    void getArguments_limitCappedAt100_shouldClampLargeLimit() {
        when(repository.findRecentArguments(1, 101)).thenReturn(List.of());
        var emptyPage = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(emptyPage);

        var result = argumentService.getArguments(1, null, null, 999);

        assertThat(result.arguments()).isEmpty();
        verify(repository).findRecentArguments(1, 101);
    }

    @Test
    void getArguments_limitCappedAt1_shouldClampSmallLimit() {
        when(repository.findRecentArguments(1, 2)).thenReturn(List.of());
        var emptyPage = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(emptyPage);

        argumentService.getArguments(1, null, null, 0);

        verify(repository).findRecentArguments(1, 2);
    }
}
