package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.DebateArgumentDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateservice.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateservice.dto.response.debate.ArgumentPageResponse;
import com.founder.debateservice.dto.response.debate.ArgumentResponse;
import com.founder.debateservice.dto.response.debate.ArgumentResponse.UserInfo;
import com.founder.debateservice.dto.response.debate.ReplyPreviewResponse;
import com.founder.debateservice.exception.error.argument.ArgumentException;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateArgumentMongoRepository;
import com.founder.debateservice.service.document.ArgumentService;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.BeforeEach;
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
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArgumentServiceTest {

    private static final Integer USER_ID = 10;
    private static final String FIRE = "\uD83D\uDD25";
    private static final String HEART = "\u2764";

    @Mock
    private DebateArgumentMongoRepository argumentRepository;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private DebateDocumentHelper helper;

    @Mock
    private DebateLiveCacheService liveCacheService;

    @Mock
    private ReactionCacheService reactionCacheService;

    @Mock
    private ReactionService reactionService;

    @Mock
    private WsPublisher wsPublisher;

    private ArgumentService service;

    @BeforeEach
    void setUp() {
        service = new ArgumentService(argumentRepository, documentMapper, helper,
                liveCacheService, reactionCacheService, reactionService, wsPublisher);
    }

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

    private DebateArgumentDocument buildArgumentDocWithTime(String argumentId, Integer userId, String content, Instant createdAt) {
        return DebateArgumentDocument.builder()
                .argumentId(argumentId)
                .user(buildUserEmbed(userId))
                .content(content)
                .side("FOR")
                .participantId(100)
                .createdAt(createdAt)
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
        var request = new ArgumentCreateRequest("valid content", null);

        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(participant);
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), eq(Map.of()), isNull()))
                .thenReturn(buildArgumentResponse("arg-uuid"));

        var result = service.addArgument(1, 10, request);

        assertThat(result.argumentId()).isEqualTo("arg-uuid");
        verify(helper).ensureLiveSideParticipant(1, 10);
        verify(helper).resolveUserEmbed(10);
        verify(argumentRepository).save(any(DebateArgumentDocument.class));
        verify(documentMapper).toArgumentResponse(any(DebateArgumentDocument.class), eq(Map.of()), isNull());
        verify(wsPublisher).publishToDebate(eq(1), eq("ARGUMENT_ADDED"), any(ArgumentResponse.class));
    }

    @Test
    void addArgument_withReply_shouldPublishReplyPreview() {
        var participant = buildParticipant(100, "FOR");
        var parent = buildArgumentDoc("parent-1", 20, "Parent content");
        var preview = ReplyPreviewResponse.builder()
                .id("parent-1")
                .side("FOR")
                .content("Parent content")
                .createdAt(parent.getCreatedAt())
                .build();
        var response = ArgumentResponse.builder()
                .argumentId("arg-1")
                .content("Reply")
                .replyTo(preview)
                .reactionCounts(Map.of())
                .build();
        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(participant);
        when(helper.resolveUserEmbed(10)).thenReturn(buildUserEmbed(10));
        when(argumentRepository.findByArgumentId(1, "parent-1")).thenReturn(Optional.of(parent));
        when(documentMapper.toArgumentReplyPreview(parent)).thenReturn(preview);
        when(documentMapper.toArgumentResponse(
                any(DebateArgumentDocument.class),
                eq(preview),
                eq(Map.of()),
                isNull())).thenReturn(response);

        var result = service.addArgument(1, 10, new ArgumentCreateRequest("Reply", "parent-1"));

        assertThat(result.replyTo()).isEqualTo(preview);
        verify(wsPublisher).publishToDebate(1, "ARGUMENT_ADDED", response);
    }

    @Test
    void addArgument_missingReply_shouldThrowArgumentNotFound() {
        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addArgument(
                1,
                10,
                new ArgumentCreateRequest("Reply", "missing")))
                .isInstanceOf(ArgumentException.class);

        verify(argumentRepository, never()).save(any());
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void addArgument_observer_shouldThrowObserverNotAllowed() {
        when(helper.ensureLiveSideParticipant(1, 10)).thenThrow(new ParticipantException(OBSERVER_ACTION_FORBIDDEN));

        assertThatThrownBy(() -> service.addArgument(1, 10, new ArgumentCreateRequest("content", null)))
                .isInstanceOf(ParticipantException.class);

        verify(argumentRepository, never()).save(any());
    }

    @Test
    void addArgument_debateNotLive_shouldThrowDebateNotLive() {
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).ensureLiveSideParticipant(1, 10);

        assertThatThrownBy(() -> service.addArgument(1, 10, new ArgumentCreateRequest("content", null)))
                .isInstanceOf(DebateException.class);

        verify(argumentRepository, never()).save(any());
    }

    @Test
    void updateArgument_success_shouldUpdateContent() {
        var doc = buildArgumentDoc("arg-1", 10, "old content");
        var updatedDoc = buildArgumentDoc("arg-1", 10, "new content");
        var response = buildArgumentResponse("arg-1");

        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(updatedDoc));
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), eq(Map.of()), isNull())).thenReturn(response);

        var result = service.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new content"));

        assertThat(result).isEqualTo(response);
        verify(helper).ensureLiveSideParticipant(1, 10);
        verify(argumentRepository).updateArgumentContent(eq(1), eq("arg-1"), eq("new content"), any(Instant.class));
        verify(documentMapper).toArgumentResponse(any(DebateArgumentDocument.class), eq(Map.of()), isNull());
        verify(wsPublisher).publishToDebate(eq(1), eq("ARGUMENT_UPDATED"), any(ArgumentResponse.class));
    }

    @Test
    void updateArgument_notOwner_shouldThrowNotOwner() {
        var doc = buildArgumentDoc("arg-1", 20, "content");

        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new content")))
                .isInstanceOf(ArgumentException.class);

        verify(argumentRepository, never()).updateArgumentContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void updateArgument_notFound_shouldThrowArgumentNotFound() {
        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateArgument(1, "arg-1", 10, new ArgumentUpdateRequest("new content")))
                .isInstanceOf(ArgumentException.class);

        verify(argumentRepository, never()).updateArgumentContent(anyInt(), anyString(), anyString(), any());
    }

    @Test
    void deleteArgument_success_shouldSoftDelete() {
        var doc = buildArgumentDoc("arg-1", 10, "content");

        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        service.deleteArgument(1, "arg-1", 10);

        verify(helper).ensureLiveSideParticipant(1, 10);
        verify(argumentRepository).softDeleteArgument(1, "arg-1");
        verify(wsPublisher).publishToDebate(eq(1), eq("ARGUMENT_DELETED"), anyMap());
    }

    @Test
    void deleteByAdmin_success_shouldSoftDeleteWithoutWebSocketPublish() {
        var doc = buildArgumentDoc("arg-1", 10, "content");
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        service.deleteByAdmin(1, "arg-1");

        verify(argumentRepository).softDeleteArgument(1, "arg-1");
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void restoreArgument_success_shouldRestoreWithoutWebSocketPublish() {
        var doc = buildArgumentDoc("arg-1", 10, "content");
        doc.setDeleted(true);
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        service.restoreArgument(1, "arg-1");

        verify(argumentRepository).restoreArgument(1, "arg-1");
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void deleteArgument_notOwner_shouldThrowNotOwner() {
        var doc = buildArgumentDoc("arg-1", 20, "content");

        when(helper.ensureLiveSideParticipant(1, 10)).thenReturn(buildParticipant(100, "FOR"));
        when(argumentRepository.findByArgumentId(1, "arg-1")).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.deleteArgument(1, "arg-1", 10))
                .isInstanceOf(ArgumentException.class);

        verify(argumentRepository, never()).softDeleteArgument(anyInt(), anyString());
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
                .isInstanceOf(ArgumentException.class);
    }

    // --- getArguments() CURSOR PAGINATION + REACTION COUNT RESOLUTION ---

    @Test
    void getArguments_noCursor_shouldFetchRecentWithRedisCounts() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        var doc2 = buildArgumentDoc("arg-2", 10, "content2");
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of(doc1, doc2));
        when(liveCacheService.isDebateCached(1)).thenReturn(true);
        when(reactionCacheService.getGroupedCounts(1, List.of("arg-1", "arg-2")))
                .thenReturn(Map.of("arg-1", Map.of(FIRE, 5)));
        when(reactionCacheService.getMyReactions(1, List.of("arg-1", "arg-2"), USER_ID))
                .thenReturn(Map.of("arg-1", FIRE));
        var resp1 = buildArgumentResponse("arg-1");
        var resp2 = buildArgumentResponse("arg-2");
        when(documentMapper.toArgumentResponse(doc1, Map.of(FIRE, 5), FIRE)).thenReturn(resp1);
        when(documentMapper.toArgumentResponse(doc2, Map.of(), null)).thenReturn(resp2);
        var expected = new ArgumentPageResponse(List.of(resp1, resp2), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        var result = service.getArguments(1, USER_ID, null, null, 10);

        assertThat(result.arguments()).hasSize(2);
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
        verify(argumentRepository).findRecentArguments(1, 11);
        verify(reactionCacheService).getGroupedCounts(1, List.of("arg-1", "arg-2"));
        verify(reactionCacheService).getMyReactions(1, List.of("arg-1", "arg-2"), USER_ID);
        verify(reactionService, never()).findReactionCountsByArgumentIds(anyInt(), anyList());
        verify(reactionService, never()).findMyReactionTypesByArgumentIds(anyInt(), anyList(), anyInt());
    }

    @Test
    void getArguments_noCursor_shouldUseMongoCountsWhenNotCached() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of(doc1));
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(1, List.of("arg-1"))).thenReturn(Map.of());
        when(reactionService.findMyReactionTypesByArgumentIds(1, List.of("arg-1"), USER_ID))
                .thenReturn(Map.of("arg-1", HEART));
        var resp1 = buildArgumentResponse("arg-1");
        when(documentMapper.toArgumentResponse(doc1, Map.of(), HEART)).thenReturn(resp1);
        var expected = new ArgumentPageResponse(List.of(resp1), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        service.getArguments(1, USER_ID, null, null, 10);

        verify(reactionService).findReactionCountsByArgumentIds(1, List.of("arg-1"));
        verify(reactionService).findMyReactionTypesByArgumentIds(1, List.of("arg-1"), USER_ID);
        verify(reactionCacheService, never()).getGroupedCounts(anyInt(), anyList());
        verify(reactionCacheService, never()).getMyReactions(anyInt(), anyList(), anyInt());
    }

    @Test
    void getArguments_liveWithoutOwnReaction_shouldPassNullMyReaction() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of(doc1));
        when(liveCacheService.isDebateCached(1)).thenReturn(true);
        when(reactionCacheService.getGroupedCounts(1, List.of("arg-1"))).thenReturn(Map.of());
        when(reactionCacheService.getMyReactions(1, List.of("arg-1"), USER_ID)).thenReturn(Map.of());
        var resp1 = buildArgumentResponse("arg-1");
        when(documentMapper.toArgumentResponse(doc1, Map.of(), null)).thenReturn(resp1);
        var expected = new ArgumentPageResponse(List.of(resp1), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        service.getArguments(1, USER_ID, null, null, 10);

        verify(documentMapper).toArgumentResponse(doc1, Map.of(), null);
    }

    @Test
    void getArguments_mongoFallbackWithoutOwnReaction_shouldPassNullMyReaction() {
        var doc1 = buildArgumentDoc("arg-1", 10, "content1");
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of(doc1));
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(1, List.of("arg-1"))).thenReturn(Map.of());
        when(reactionService.findMyReactionTypesByArgumentIds(1, List.of("arg-1"), USER_ID))
                .thenReturn(Map.of());
        var resp1 = buildArgumentResponse("arg-1");
        when(documentMapper.toArgumentResponse(doc1, Map.of(), null)).thenReturn(resp1);
        var expected = new ArgumentPageResponse(List.of(resp1), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        service.getArguments(1, USER_ID, null, null, 10);

        verify(documentMapper).toArgumentResponse(doc1, Map.of(), null);
    }

    @Test
    void getArguments_noCursor_hasOlder_shouldTrimAndIndicate() {
        var docs = new java.util.ArrayList<DebateArgumentDocument>();
        for (int i = 0; i < 11; i++) docs.add(buildArgumentDoc("arg-" + i, 10, "c" + i));
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(docs);
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(anyInt(), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), any(), any())).thenReturn(buildArgumentResponse("x"));
        var expected = new ArgumentPageResponse(List.of(), true, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(true), eq(false))).thenReturn(expected);

        var result = service.getArguments(1, USER_ID, null, null, 10);

        assertThat(result.hasOlder()).isTrue();
        assertThat(result.hasNewer()).isFalse();
    }

    @Test
    void getArguments_cursorBefore_shouldFetchOlder() {
        var cursorTime = Instant.parse("2025-06-01T12:00:00Z");
        var cursorDoc = buildArgumentDocWithTime("cursor-1", 10, "cursor", cursorTime);
        when(argumentRepository.findByArgumentId(1, "cursor-1")).thenReturn(Optional.of(cursorDoc));
        var olderDoc = buildArgumentDocWithTime("older-1", 10, "older", Instant.parse("2025-06-01T11:00:00Z"));
        when(argumentRepository.findArgumentsBefore(1, cursorTime, 11)).thenReturn(List.of(olderDoc));
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(1, List.of("older-1"))).thenReturn(Map.of());
        var resp = buildArgumentResponse("older-1");
        when(documentMapper.toArgumentResponse(olderDoc, Map.of(), null)).thenReturn(resp);
        var expected = new ArgumentPageResponse(List.of(resp), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        var result = service.getArguments(1, USER_ID, "cursor-1", "BEFORE", 10);

        assertThat(result.arguments()).hasSize(1);
        verify(argumentRepository).findArgumentsBefore(1, cursorTime, 11);
        verify(argumentRepository, never()).findArgumentsAfter(anyInt(), any(), anyInt());
    }

    @Test
    void getArguments_cursorAfter_shouldFetchNewer() {
        var cursorTime = Instant.parse("2025-06-01T12:00:00Z");
        var cursorDoc = buildArgumentDocWithTime("cursor-1", 10, "cursor", cursorTime);
        when(argumentRepository.findByArgumentId(1, "cursor-1")).thenReturn(Optional.of(cursorDoc));
        var newerDoc = buildArgumentDocWithTime("newer-1", 10, "newer", Instant.parse("2025-06-01T13:00:00Z"));
        when(argumentRepository.findArgumentsAfter(1, cursorTime, 11)).thenReturn(List.of(newerDoc));
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(1, List.of("newer-1"))).thenReturn(Map.of());
        var resp = buildArgumentResponse("newer-1");
        when(documentMapper.toArgumentResponse(newerDoc, Map.of(), null)).thenReturn(resp);
        var expected = new ArgumentPageResponse(List.of(resp), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        var result = service.getArguments(1, USER_ID, "cursor-1", "AFTER", 10);

        assertThat(result.arguments()).hasSize(1);
        verify(argumentRepository).findArgumentsAfter(1, cursorTime, 11);
        verify(argumentRepository, never()).findArgumentsBefore(anyInt(), any(), anyInt());
    }

    @Test
    void getArguments_cursorBefore_hasOlder_shouldTrimAndIndicate() {
        var cursorTime = Instant.parse("2025-06-01T12:00:00Z");
        var cursorDoc = buildArgumentDocWithTime("cursor-1", 10, "cursor", cursorTime);
        when(argumentRepository.findByArgumentId(1, "cursor-1")).thenReturn(Optional.of(cursorDoc));
        var docs = new java.util.ArrayList<DebateArgumentDocument>();
        for (int i = 0; i < 11; i++) docs.add(buildArgumentDoc("older-" + i, 10, "c" + i));
        when(argumentRepository.findArgumentsBefore(1, cursorTime, 11)).thenReturn(docs);
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(anyInt(), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), any(), any())).thenReturn(buildArgumentResponse("x"));
        var expected = new ArgumentPageResponse(List.of(), true, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(true), eq(false))).thenReturn(expected);

        var result = service.getArguments(1, USER_ID, "cursor-1", "BEFORE", 10);

        assertThat(result.hasOlder()).isTrue();
        assertThat(result.hasNewer()).isFalse();
    }

    @Test
    void getArguments_cursorAfter_hasNewer_shouldTrimAndIndicate() {
        var cursorTime = Instant.parse("2025-06-01T12:00:00Z");
        var cursorDoc = buildArgumentDocWithTime("cursor-1", 10, "cursor", cursorTime);
        when(argumentRepository.findByArgumentId(1, "cursor-1")).thenReturn(Optional.of(cursorDoc));
        var docs = new java.util.ArrayList<DebateArgumentDocument>();
        for (int i = 0; i < 11; i++) docs.add(buildArgumentDoc("newer-" + i, 10, "c" + i));
        when(argumentRepository.findArgumentsAfter(1, cursorTime, 11)).thenReturn(docs);
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(anyInt(), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(any(DebateArgumentDocument.class), any(), any())).thenReturn(buildArgumentResponse("x"));
        var expected = new ArgumentPageResponse(List.of(), false, true);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(true))).thenReturn(expected);

        var result = service.getArguments(1, USER_ID, "cursor-1", "AFTER", 10);

        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isTrue();
    }

    @Test
    void getArguments_zeroLimit_shouldCapToMinimum() {
        when(argumentRepository.findRecentArguments(1, 2)).thenReturn(List.of());
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(anyInt(), anyList())).thenReturn(Map.of());
        var expected = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        service.getArguments(1, USER_ID, null, null, 0);

        verify(argumentRepository).findRecentArguments(1, 2);
    }

    @Test
    void getArguments_excessiveLimit_shouldCapToMaximum() {
        when(argumentRepository.findRecentArguments(1, 101)).thenReturn(List.of());
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(anyInt(), anyList())).thenReturn(Map.of());
        var expected = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        service.getArguments(1, USER_ID, null, null, 500);

        verify(argumentRepository).findRecentArguments(1, 101);
    }

    @Test
    void getArguments_cursorNotFound_shouldThrowArgumentNotFound() {
        when(argumentRepository.findByArgumentId(1, "missing-cursor")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getArguments(1, USER_ID, "missing-cursor", "BEFORE", 10))
                .isInstanceOf(ArgumentException.class);

        verify(argumentRepository, never()).findArgumentsBefore(anyInt(), any(), anyInt());
        verify(argumentRepository, never()).findArgumentsAfter(anyInt(), any(), anyInt());
    }

    @Test
    void getArguments_nullDirection_shouldDefaultToBefore() {
        var cursorTime = Instant.parse("2025-06-01T12:00:00Z");
        var cursorDoc = buildArgumentDocWithTime("cursor-1", 10, "cursor", cursorTime);
        when(argumentRepository.findByArgumentId(1, "cursor-1")).thenReturn(Optional.of(cursorDoc));
        when(argumentRepository.findArgumentsBefore(1, cursorTime, 11)).thenReturn(List.of());
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(anyInt(), anyList())).thenReturn(Map.of());
        var expected = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        service.getArguments(1, USER_ID, "cursor-1", null, 10);

        verify(argumentRepository).findArgumentsBefore(1, cursorTime, 11);
        verify(argumentRepository, never()).findArgumentsAfter(anyInt(), any(), anyInt());
    }

    @Test
    void getArguments_emptyResult_shouldReturnEmptyPage() {
        when(argumentRepository.findRecentArguments(1, 11)).thenReturn(List.of());
        when(liveCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(anyInt(), anyList())).thenReturn(Map.of());
        var expected = new ArgumentPageResponse(List.of(), false, false);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false))).thenReturn(expected);

        var result = service.getArguments(1, USER_ID, null, null, 10);

        assertThat(result.arguments()).isEmpty();
        assertThat(result.hasOlder()).isFalse();
        assertThat(result.hasNewer()).isFalse();
    }
}
