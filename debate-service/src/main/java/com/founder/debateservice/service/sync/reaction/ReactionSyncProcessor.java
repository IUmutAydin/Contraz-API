package com.founder.debateservice.service.sync.reaction;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateReactionMongoRepository;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReactionSyncProcessor {

    private final ReactionCacheService reactionCacheService;
    private final ReactionService reactionService;
    private final DebateReactionMongoRepository reactionRepository;
    private final MongoUserProfileRepository userProfileRepository;
    private final DocumentMapper documentMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;

    public void finalFlush(Integer debateId) {
        String sealedKey = ReactionCacheService.SEALED_KEY_PREFIX + debateId;
        redisTemplate.opsForValue().set(sealedKey, "1",
                Duration.ofSeconds(redisProperties.getDebateTtlSeconds()));

        ReactionState state = reactionCacheService.getReactionState(debateId);
        if (state.entries().isEmpty()) {
            if (state.skippedCount() > 0) {
                log.warn("Skipped {} malformed reaction state entries for debateId={}", state.skippedCount(), debateId);
            }
            reactionCacheService.deleteReactionKeys(debateId);
            log.info("No reaction state for debateId={}, keys cleaned", debateId);
            return;
        }

        Map<ReactionKey, DebateReactionRow> actual = loadActualRows(debateId);

        List<ReactionKey> insertKeys = new ArrayList<>();
        List<TypeChange> typeChanges = new ArrayList<>();
        for (var entry : state.entries().entrySet()) {
            DebateReactionRow row = actual.get(entry.getKey());
            if (row == null) {
                insertKeys.add(entry.getKey());
            } else if (!entry.getValue().type().equals(row.type())) {
                typeChanges.add(new TypeChange(entry.getKey(), entry.getValue().type()));
            }
        }

        List<ReactionKey> deleteKeys = new ArrayList<>();
        if (state.skippedCount() == 0) {
            for (ReactionKey key : actual.keySet()) {
                if (!state.entries().containsKey(key)) deleteKeys.add(key);
            }
        } else {
            log.warn("Skipped {} malformed reaction state entries; delete reconciliation suppressed for debateId={}",
                    state.skippedCount(), debateId);
        }

        Set<Integer> userIds = new HashSet<>();
        for (ReactionKey key : insertKeys) {
            userIds.add(key.userId());
        }
        Map<Integer, UserEmbed> userEmbeds = resolveUserEmbeds(userIds);

        List<DebateReactionDocument> inserts = new ArrayList<>();
        for (ReactionKey key : insertKeys) {
            StateEntry stateEntry = state.entries().get(key);
            var userEmbed = userEmbeds.getOrDefault(key.userId(),
                    UserEmbed.builder().userId(key.userId()).build());
            inserts.add(DebateReactionDocument.builder()
                    .argumentId(key.argumentId())
                    .session(SessionEmbed.builder().debateId(debateId).build())
                    .user(userEmbed)
                    .type(stateEntry.type())
                    .createdAt(stateEntry.createdAt())
                    .build());
        }

        if (!inserts.isEmpty()) reactionService.bulkSave(inserts);
        if (!typeChanges.isEmpty()) reactionService.bulkUpdateType(debateId, typeChanges);
        if (!deleteKeys.isEmpty()) reactionService.bulkDelete(debateId, deleteKeys);

        reactionCacheService.deleteReactionKeys(debateId);

        log.info("Flushed reaction rows for debateId={} ({} inserts, {} type updates, {} deletes)",
                debateId, inserts.size(), typeChanges.size(), deleteKeys.size());
    }

    private Map<ReactionKey, DebateReactionRow> loadActualRows(Integer debateId) {
        var rows = reactionRepository.findReactionRowsByDebate(debateId);
        Map<ReactionKey, DebateReactionRow> actual = new LinkedHashMap<>();
        for (var row : rows) {
            if (row.argumentId() == null || row.userId() == null) {
                log.warn("Skipping reaction row with missing identity for debateId={} argumentId={} userId={}",
                        debateId, row.argumentId(), row.userId());
                continue;
            }
            actual.put(new ReactionKey(row.argumentId(), row.userId()), row);
        }
        return actual;
    }

    private Map<Integer, UserEmbed> resolveUserEmbeds(Set<Integer> userIds) {
        if (userIds.isEmpty()) return Map.of();
        var profiles = userProfileRepository.findByUserIdIn(userIds);
        return profiles.stream()
                .collect(Collectors.toMap(
                        UserProfileDocument::getUserId,
                        documentMapper::toUserEmbed,
                        (a, b) -> a));
    }
}
