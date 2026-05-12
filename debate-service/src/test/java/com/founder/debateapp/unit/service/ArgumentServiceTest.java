// ArgumentService unit test — Mongo-First argument CRUD with Redis/MongoDB reaction counts split
package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateArgumentDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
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
import com.founder.debateapp.service.document.ReactionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArgumentServiceTest {

    @Mock
    private DebateArgumentMongoRepository argumentRepository;

    @Mock
    private ReactionService reactionService;

    @Mock
    private ReactionCacheService reactionCacheService;

    @Mock
    private DebateCacheService debateCacheService;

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
    void getArguments_noCursor_shouldReturnRecent() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        var doc2 = buildArgumentDoc("arg-2", 10, "content2");
        var r1 = buildArgumentResponse("arg-1");
        var r2 = buildArgumentResponse("arg-2");
        var page = new ArgumentPageResponse(List.of(r1, r2), false, false);

        doNothing().when(helper).requireAcceptedForRead(1, 10);
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of(doc1, doc2));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList()))
                .thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), ArgumentMatchers.<Map<String, Integer>>any()))
                .thenReturn(r1, r2);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(page);

        var result = service.getArguments(1, 10, null, null, 10);

        assertThat(result).isEqualTo(page);
        assertThat(result.arguments()).hasSize(2);
        verify(argumentRepository).findRecentArguments(1, 11);
        verify(reactionService).findReactionCountsByArgumentIds(eq(1), anyList());
        verify(reactionCacheService, never()).getGroupedCounts(anyInt(), anyList());
    }

    @Test
    void getArguments_cursorBefore_shouldReturnOlder() {
        var cursorDoc = buildArgumentDoc("cursor-1", 10, "cursor content");
        var doc1 = buildArgumentDoc("arg-1", 10, "older content");
        var r1 = buildArgumentResponse("arg-1");
        var page = new ArgumentPageResponse(List.of(r1), true, false);

        doNothing().when(helper).requireAcceptedForRead(1, 10);
        when(argumentRepository.findByArgumentId(1, "cursor-1")).thenReturn(Optional.of(cursorDoc));
        when(argumentRepository.findArgumentsBefore(eq(1), any(Instant.class), eq(11)))
                .thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList()))
                .thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), ArgumentMatchers.<Map<String, Integer>>any()))
                .thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(page);

        var result = service.getArguments(1, 10, "cursor-1", "BEFORE", 10);

        assertThat(result).isEqualTo(page);
        verify(argumentRepository).findArgumentsBefore(eq(1), any(Instant.class), eq(11));
    }

    @Test
    void getArguments_cursorAfter_shouldReturnNewer() {
        var cursorDoc = buildArgumentDoc("cursor-1", 10, "cursor content");
        var doc1 = buildArgumentDoc("arg-1", 10, "newer content");
        var r1 = buildArgumentResponse("arg-1");
        var page = new ArgumentPageResponse(List.of(r1), false, false);

        doNothing().when(helper).requireAcceptedForRead(1, 10);
        when(argumentRepository.findByArgumentId(1, "cursor-1")).thenReturn(Optional.of(cursorDoc));
        when(argumentRepository.findArgumentsAfter(eq(1), any(Instant.class), eq(11)))
                .thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList()))
                .thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), ArgumentMatchers.<Map<String, Integer>>any()))
                .thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(page);

        var result = service.getArguments(1, 10, "cursor-1", "AFTER", 10);

        assertThat(result).isEqualTo(page);
        verify(argumentRepository).findArgumentsAfter(eq(1), any(Instant.class), eq(11));
    }

    @Test
    void getArguments_liveDebate_shouldUseRedisCounts() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        var r1 = buildArgumentResponse("arg-1");
        var page = new ArgumentPageResponse(List.of(r1), false, false);

        doNothing().when(helper).requireAcceptedForRead(1, 10);
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(true);
        when(reactionCacheService.getGroupedCounts(eq(1), anyList()))
                .thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), ArgumentMatchers.<Map<String, Integer>>any()))
                .thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(page);

        var result = service.getArguments(1, 10, null, null, 10);

        assertThat(result).isEqualTo(page);
        verify(reactionCacheService).getGroupedCounts(eq(1), anyList());
        verify(reactionService, never()).findReactionCountsByArgumentIds(anyInt(), anyList());
    }

    @Test
    void getArguments_completedDebate_shouldUseMongoCounts() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        var r1 = buildArgumentResponse("arg-1");
        var page = new ArgumentPageResponse(List.of(r1), false, false);

        doNothing().when(helper).requireAcceptedForRead(1, 10);
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList()))
                .thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), ArgumentMatchers.<Map<String, Integer>>any()))
                .thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(page);

        var result = service.getArguments(1, 10, null, null, 10);

        assertThat(result).isEqualTo(page);
        verify(reactionService).findReactionCountsByArgumentIds(eq(1), anyList());
        verify(reactionCacheService, never()).getGroupedCounts(anyInt(), anyList());
    }

    @Test
    void getArguments_pagination_hasOlderSetWhenMoreThanLimit() {
        var docs = java.util.stream.IntStream.range(0, 11)
                .mapToObj(i -> buildArgumentDoc("arg-" + i, 10, "content" + i))
                .toList();
        var responses = docs.subList(0, 10).stream()
                .map(d -> buildArgumentResponse(d.getArgumentId()))
                .toList();
        var page = new ArgumentPageResponse(responses, true, false);

        doNothing().when(helper).requireAcceptedForRead(1, 10);
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(docs);
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList()))
                .thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), anyMap()))
                .thenReturn(buildArgumentResponse("arg-a"), buildArgumentResponse("arg-b"),
                        buildArgumentResponse("arg-c"), buildArgumentResponse("arg-d"),
                        buildArgumentResponse("arg-e"), buildArgumentResponse("arg-f"),
                        buildArgumentResponse("arg-g"), buildArgumentResponse("arg-h"),
                        buildArgumentResponse("arg-i"), buildArgumentResponse("arg-j"));
        when(documentMapper.toArgumentPageResponse(anyList(), eq(true), eq(false))).thenReturn(page);

        var result = service.getArguments(1, 10, null, null, 10);

        assertThat(result.hasOlder()).isTrue();
        assertThat(result.hasNewer()).isFalse();
        verify(documentMapper).toArgumentPageResponse(anyList(), eq(true), eq(false));
    }
}
