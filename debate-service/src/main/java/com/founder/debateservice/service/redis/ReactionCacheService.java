package com.founder.debateservice.service.redis;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.dto.request.debate.ReactionRequest;
import com.founder.debateservice.dto.response.debate.ReactionResponse;
import com.founder.debateservice.dto.response.debate.ReactionResponse.UserInfo;
import com.founder.debateservice.exception.error.reaction.ReactionException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.properties.ReactionProperties;
import com.founder.debateservice.service.sync.reaction.ReactionKey;
import com.founder.debateservice.service.sync.reaction.ReactionState;
import com.founder.debateservice.service.sync.reaction.StateEntry;
import com.founder.debateservice.websocket.dto.ReactionSnapshot;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReactionCacheService {

    public static final String STATE_KEY_PREFIX = "debate:reaction:state:";
    public static final String COUNTS_KEY_PREFIX = "debate:reactions:";
    public static final String SEALED_KEY_PREFIX = "debate:reactions:sealed:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final ReactionProperties reactionProperties;
    private final ReactionEmojiValidator reactionEmojiValidator;
    private final RedisScript<Long> addReactionScript;
    private final RedisScript<Long> updateReactionScript;
    private final RedisScript<Long> deleteReactionScript;
    private final WsPublisher wsPublisher;

    public ReactionResponse addReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        String stateKey = STATE_KEY_PREFIX + debateId;
        String countsKey = COUNTS_KEY_PREFIX + debateId;
        String sealedKey = SEALED_KEY_PREFIX + debateId;
        String type = reactionEmojiValidator.normalize(request.type());
        long ttl = redisProperties.getDebateTtlSeconds();
        Instant now = Instant.now();

        Long result = redisTemplate.execute(addReactionScript,
                List.of(stateKey, countsKey, sealedKey),
                argumentId, type, userId.toString(), String.valueOf(now.toEpochMilli()),
                String.valueOf(ttl), String.valueOf(reactionProperties.getMaxCountCells()));
        if (result == null || result == 0) {
            throw new ReactionException(BusinessErrorCodes.REACTION_ALREADY_EXISTS);
        }
        if (result == -1) {
            log.warn("Reaction write rejected: debate sealed, debateId={} argId={} userId={}", debateId, argumentId, userId);
            return new ReactionResponse(argumentId, new UserInfo(userId, null, null, null, null), type, now);
        }
        if (result == 3) {
            log.warn("Reaction write rejected: distinct emoji limit reached, debateId={} argId={} userId={}", debateId, argumentId, userId);
            return new ReactionResponse(argumentId, new UserInfo(userId, null, null, null, null), type, now);
        }

        log.debug("Added reaction debateId={} argId={} userId={} type={}", debateId, argumentId, userId, type);
        publishReactionSnapshot(debateId, argumentId, type);
        return new ReactionResponse(argumentId, new UserInfo(userId, null, null, null, null), type, now);
    }

    public ReactionResponse updateReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        String stateKey = STATE_KEY_PREFIX + debateId;
        String countsKey = COUNTS_KEY_PREFIX + debateId;
        String sealedKey = SEALED_KEY_PREFIX + debateId;
        String newType = reactionEmojiValidator.normalize(request.type());
        long ttl = redisProperties.getDebateTtlSeconds();

        Long result = redisTemplate.execute(updateReactionScript,
                List.of(stateKey, countsKey, sealedKey),
                argumentId, newType, userId.toString(), String.valueOf(ttl));
        if (result == null || result == 0) {
            throw new ReactionException(BusinessErrorCodes.REACTION_NOT_FOUND);
        }
        if (result == -1) {
            log.warn("Reaction write rejected: debate sealed, debateId={} argId={} userId={}", debateId, argumentId, userId);
            return new ReactionResponse(argumentId, new UserInfo(userId, null, null, null, null), newType, Instant.now());
        }

        log.debug("Updated reaction debateId={} argId={} userId={} type={}", debateId, argumentId, userId, newType);
        publishReactionSnapshot(debateId, argumentId, newType);
        return new ReactionResponse(argumentId, new UserInfo(userId, null, null, null, null), newType, Instant.now());
    }

    public void deleteReaction(Integer debateId, String argumentId, Integer userId) {
        String stateKey = STATE_KEY_PREFIX + debateId;
        String countsKey = COUNTS_KEY_PREFIX + debateId;
        String sealedKey = SEALED_KEY_PREFIX + debateId;
        long ttl = redisProperties.getDebateTtlSeconds();

        Long result = redisTemplate.execute(deleteReactionScript,
                List.of(stateKey, countsKey, sealedKey),
                argumentId, userId.toString(), String.valueOf(ttl));
        if (result == null || result == 0) {
            throw new ReactionException(BusinessErrorCodes.REACTION_NOT_FOUND);
        }
        if (result == -1) {
            log.warn("Reaction write rejected: debate sealed, debateId={} argId={} userId={}", debateId, argumentId, userId);
            return;
        }

        log.debug("Deleted reaction debateId={} argId={} userId={}", debateId, argumentId, userId);
        publishReactionSnapshot(debateId, argumentId, null);
    }

    public Map<String, Map<String, Integer>> getGroupedCounts(Integer debateId, List<String> argIds) {
        List<String> popular = reactionProperties.getPopular();
        if (argIds == null || argIds.isEmpty() || popular.isEmpty()) return Map.of();

        List<Object> fields = new ArrayList<>();
        for (String argId : argIds) {
            for (String emoji : popular) {
                fields.add(argId + ":" + emoji);
            }
        }
        List<Object> values = redisTemplate.opsForHash().multiGet(COUNTS_KEY_PREFIX + debateId, fields);
        if (values == null || values.isEmpty()) return Map.of();

        Map<String, Map<String, Integer>> result = new LinkedHashMap<>();
        int popularSize = popular.size();
        for (int g = 0; g < argIds.size(); g++) {
            String argId = argIds.get(g);
            for (int t = 0; t < popularSize; t++) {
                Object val = values.get(g * popularSize + t);
                if (val == null) continue;
                result.computeIfAbsent(argId, k -> new LinkedHashMap<>())
                        .put(popular.get(t), Integer.parseInt(val.toString()));
            }
        }
        return result;
    }

    public ReactionState getReactionState(Integer debateId) {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(STATE_KEY_PREFIX + debateId);
        if (entries.isEmpty()) return new ReactionState(Map.of(), 0);

        Map<ReactionKey, StateEntry> state = new LinkedHashMap<>();
        int skippedCount = 0;
        for (var entry : entries.entrySet()) {
            String field = entry.getKey().toString();
            String value = entry.getValue().toString();
            int fieldSep = field.indexOf(':');
            int valueSep = value.indexOf('|');
            if (fieldSep <= 0 || valueSep <= 0) {
                skippedCount++;
                log.warn("Skipping malformed reaction state entry for debateId={} field={}", debateId, field);
                continue;
            }
            try {
                var key = new ReactionKey(
                        field.substring(0, fieldSep),
                        Integer.valueOf(field.substring(fieldSep + 1)));
                var stateEntry = new StateEntry(
                        value.substring(0, valueSep),
                        Instant.ofEpochMilli(Long.parseLong(value.substring(valueSep + 1))));
                state.put(key, stateEntry);
            } catch (NumberFormatException e) {
                skippedCount++;
                log.warn("Skipping unparseable reaction state entry for debateId={} field={}", debateId, field);
            }
        }
        return new ReactionState(state, skippedCount);
    }

    public void deleteReactionKeys(Integer debateId) {
        redisTemplate.delete(List.of(
                STATE_KEY_PREFIX + debateId,
                COUNTS_KEY_PREFIX + debateId));
        log.info("Deleted reaction state and count keys for debateId={} (sealed key kept as no-op guard)", debateId);
    }

    private void publishReactionSnapshot(Integer debateId, String argumentId, String userReaction) {
        var grouped = getGroupedCounts(debateId, List.of(argumentId));
        Map<String, Integer> counts = new LinkedHashMap<>(grouped.getOrDefault(argumentId, Map.of()));
        if (userReaction != null && !counts.containsKey(userReaction)) {
            Object val = redisTemplate.opsForHash().get(COUNTS_KEY_PREFIX + debateId, argumentId + ":" + userReaction);
            if (val != null) {
                counts.put(userReaction, Integer.parseInt(val.toString()));
            }
        }
        var snapshot = ReactionSnapshot.builder()
                .argumentId(argumentId)
                .reactionCounts(counts)
                .userReaction(userReaction)
                .build();
        wsPublisher.publishToDebate(debateId, "REACTION_UPDATED", snapshot);
    }
}
