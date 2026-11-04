package com.founder.debateservice.unit.service;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateReactionMongoRepository;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import com.founder.debateservice.service.sync.reaction.DebateReactionRow;
import com.founder.debateservice.service.sync.reaction.ReactionKey;
import com.founder.debateservice.service.sync.reaction.ReactionState;
import com.founder.debateservice.service.sync.reaction.ReactionSyncProcessor;
import com.founder.debateservice.service.sync.reaction.StateEntry;
import com.founder.debateservice.service.sync.reaction.TypeChange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReactionSyncProcessorTest {

    @Mock private ReactionCacheService reactionCacheService;
    @Mock private ReactionService reactionService;
    @Mock private DebateReactionMongoRepository reactionRepository;
    @Mock private MongoUserProfileRepository userProfileRepository;
    @Mock private DocumentMapper documentMapper;
    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private ValueOperations<String, Object> valueOps;
    @Mock private RedisProperties redisProperties;

    @InjectMocks private ReactionSyncProcessor processor;

    private static final int DEBATE_ID = 1;
    private static final String SEALED_KEY = "debate:reactions:sealed:1";

    @BeforeEach
    void setUp() {
        lenient().when(redisProperties.getDebateTtlSeconds()).thenReturn(7200L);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
        lenient().when(reactionRepository.findReactionRowsByDebate(anyInt())).thenReturn(List.of());
    }

    private ReactionState state(Map<ReactionKey, StateEntry> entries, int skippedCount) {
        return new ReactionState(entries, skippedCount);
    }

    private Map<ReactionKey, StateEntry> entries(Object... fieldValuePairs) {
        Map<ReactionKey, StateEntry> map = new LinkedHashMap<>();
        for (int i = 0; i < fieldValuePairs.length; i += 4) {
            map.put(new ReactionKey((String) fieldValuePairs[i], (Integer) fieldValuePairs[i + 1]),
                    new StateEntry((String) fieldValuePairs[i + 2], (Instant) fieldValuePairs[i + 3]));
        }
        return map;
    }

    private UserProfileDocument profile(int userId, String firstName) {
        return UserProfileDocument.builder().userId(userId).firstName(firstName).build();
    }

    @Test
    void finalFlush_shouldSealBeforeReadingState() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(Map.of(), 0));

        processor.finalFlush(DEBATE_ID);

        InOrder inOrder = inOrder(valueOps, reactionCacheService);
        inOrder.verify(valueOps).set(SEALED_KEY, "1", Duration.ofSeconds(7200));
        inOrder.verify(reactionCacheService).getReactionState(DEBATE_ID);
    }

    @Test
    void finalFlush_emptyState_shouldCleanKeysAndSkipMongo() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(Map.of(), 0));

        processor.finalFlush(DEBATE_ID);

        verify(reactionCacheService).deleteReactionKeys(DEBATE_ID);
        verify(reactionRepository, never()).findReactionRowsByDebate(anyInt());
        verifyNoInteractions(reactionService);
        verifyNoInteractions(userProfileRepository);
    }

    @Test
    void finalFlush_emptyStateWithSkippedEntries_shouldCleanKeysAndSkipMongo() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(Map.of(), 3));

        processor.finalFlush(DEBATE_ID);

        verify(reactionCacheService).deleteReactionKeys(DEBATE_ID);
        verifyNoInteractions(reactionService);
    }

    @Test
    void finalFlush_newEntries_shouldBulkSaveWithStateTimestampAndEmbed() {
        var createdAt = Instant.now().minusSeconds(60);
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "FIRE", createdAt), 0));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(profile(10, "Jane")));
        when(documentMapper.toUserEmbed(any(UserProfileDocument.class)))
                .thenReturn(UserEmbed.builder().userId(10).firstName("Jane").build());

        processor.finalFlush(DEBATE_ID);

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<List<DebateReactionDocument>> captor =
                ArgumentCaptor.forClass((Class) List.class);
        verify(reactionService).bulkSave(captor.capture());

        assertThat(captor.getValue()).hasSize(1);
        var saved = captor.getValue().getFirst();
        assertThat(saved.getArgumentId()).isEqualTo("arg1");
        assertThat(saved.getSession().getDebateId()).isEqualTo(DEBATE_ID);
        assertThat(saved.getUser().getUserId()).isEqualTo(10);
        assertThat(saved.getUser().getFirstName()).isEqualTo("Jane");
        assertThat(saved.getType()).isEqualTo("FIRE");
        assertThat(saved.getCreatedAt()).isEqualTo(createdAt);

        verify(reactionService, never()).bulkUpdateType(anyInt(), anyList());
        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
        verify(reactionCacheService).deleteReactionKeys(DEBATE_ID);
    }

    @Test
    void finalFlush_missingProfile_shouldFallbackToUserIdOnlyEmbed() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 99, "FIRE", Instant.now()), 0));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of());

        processor.finalFlush(DEBATE_ID);

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<List<DebateReactionDocument>> captor =
                ArgumentCaptor.forClass((Class) List.class);
        verify(reactionService).bulkSave(captor.capture());

        var saved = captor.getValue().getFirst();
        assertThat(saved.getUser().getUserId()).isEqualTo(99);
        assertThat(saved.getUser().getFirstName()).isNull();
    }

    @Test
    void finalFlush_duplicateUsers_shouldResolveProfilesOnce() {
        var now = Instant.now();
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "FIRE", now, "arg2", 10, "HEART", now, "arg3", 10, "CLAP", now), 0));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(profile(10, "Jane")));
        when(documentMapper.toUserEmbed(any(UserProfileDocument.class)))
                .thenReturn(UserEmbed.builder().userId(10).firstName("Jane").build());

        processor.finalFlush(DEBATE_ID);

        verify(userProfileRepository).findByUserIdIn(Set.of(10));
        verify(reactionService).bulkSave(anyList());
    }

    @Test
    void finalFlush_typeChanged_shouldBulkUpdateTypeOnly() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "HEART", Instant.now()), 0));
        when(reactionRepository.findReactionRowsByDebate(DEBATE_ID))
                .thenReturn(List.of(new DebateReactionRow("arg1", 10, "FIRE")));

        processor.finalFlush(DEBATE_ID);

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<List<TypeChange>> captor =
                ArgumentCaptor.forClass((Class) List.class);
        verify(reactionService).bulkUpdateType(eq(DEBATE_ID), captor.capture());

        assertThat(captor.getValue())
                .containsExactly(new TypeChange(new ReactionKey("arg1", 10), "HEART"));
        verify(reactionService, never()).bulkSave(anyList());
        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
        verifyNoInteractions(userProfileRepository);
    }

    @Test
    void finalFlush_missingFromState_shouldBulkDelete() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "FIRE", Instant.now()), 0));
        when(reactionRepository.findReactionRowsByDebate(DEBATE_ID)).thenReturn(List.of(
                new DebateReactionRow("arg1", 10, "FIRE"),
                new DebateReactionRow("arg2", 20, "HEART")));

        processor.finalFlush(DEBATE_ID);

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<List<ReactionKey>> captor =
                ArgumentCaptor.forClass((Class) List.class);
        verify(reactionService).bulkDelete(eq(DEBATE_ID), captor.capture());

        assertThat(captor.getValue()).containsExactly(new ReactionKey("arg2", 20));
        verify(reactionService, never()).bulkSave(anyList());
        verify(reactionService, never()).bulkUpdateType(anyInt(), anyList());
    }

    @Test
    void finalFlush_matchingRows_shouldOnlyCleanKeys() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "FIRE", Instant.now()), 0));
        when(reactionRepository.findReactionRowsByDebate(DEBATE_ID))
                .thenReturn(List.of(new DebateReactionRow("arg1", 10, "FIRE")));

        processor.finalFlush(DEBATE_ID);

        verify(reactionService, never()).bulkSave(anyList());
        verify(reactionService, never()).bulkUpdateType(anyInt(), anyList());
        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
        verify(reactionCacheService).deleteReactionKeys(DEBATE_ID);
    }

    @Test
    void finalFlush_skippedStateEntries_shouldSuppressDeleteReconciliation() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "FIRE", Instant.now()), 2));
        when(reactionRepository.findReactionRowsByDebate(DEBATE_ID)).thenReturn(List.of(
                new DebateReactionRow("arg1", 10, "FIRE"),
                new DebateReactionRow("arg2", 20, "HEART")));

        processor.finalFlush(DEBATE_ID);

        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
        verify(reactionCacheService).deleteReactionKeys(DEBATE_ID);
    }

    @Test
    void finalFlush_skippedStateEntries_shouldStillApplyInsertsAndTypeUpdates() {
        var createdAt = Instant.now();
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "FIRE", createdAt, "arg2", 20, "HEART", createdAt), 1));
        when(reactionRepository.findReactionRowsByDebate(DEBATE_ID))
                .thenReturn(List.of(new DebateReactionRow("arg2", 20, "CLAP")));

        processor.finalFlush(DEBATE_ID);

        verify(reactionService).bulkSave(anyList());
        verify(reactionService).bulkUpdateType(eq(DEBATE_ID), anyList());
        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
    }

    @Test
    void finalFlush_actualRowWithMissingIdentity_shouldSkipRowFromReconciliation() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(
                entries("arg1", 10, "FIRE", Instant.now()), 0));
        when(reactionRepository.findReactionRowsByDebate(DEBATE_ID)).thenReturn(List.of(
                new DebateReactionRow("arg9", null, "HEART"),
                new DebateReactionRow(null, 30, "HEART")));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of());

        processor.finalFlush(DEBATE_ID);

        verify(reactionService).bulkSave(anyList());
        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
    }

    @Test
    void finalFlush_skippedEntriesWithNoValidState_shouldNotReconcileDeletes() {
        when(reactionCacheService.getReactionState(DEBATE_ID)).thenReturn(state(Map.of(), 1));
        when(reactionRepository.findReactionRowsByDebate(DEBATE_ID)).thenReturn(List.of());

        processor.finalFlush(DEBATE_ID);

        verify(reactionRepository, never()).findReactionRowsByDebate(anyInt());
        verifyNoInteractions(reactionService);
    }
}
