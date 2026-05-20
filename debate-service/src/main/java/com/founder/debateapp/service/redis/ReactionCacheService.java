package com.founder.debateapp.service.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.ReactionType;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.dto.response.debate.ReactionResponse.UserInfo;
import com.founder.debateapp.exception.error.debate.DuplicateReactionException;
import com.founder.debateapp.exception.error.debate.ReactionNotFoundException;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.sync.reaction.PendingReaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReactionCacheService {

    private static final String COUNTS_KEY_PREFIX = "debate:reactions:";
    private static final String USER_KEY_PREFIX = "debate:reaction:user:";
    private static final String PENDING_KEY_PREFIX = "debate:reactions:pending:";
    private static final String USERS_KEY_PREFIX = "debate:reaction:users:";

    private static final DefaultRedisScript<Long> ADD_REACTION_SCRIPT;

    static {
        ADD_REACTION_SCRIPT = new DefaultRedisScript<>(
                "if redis.call('HEXISTS', KEYS[1], ARGV[1]) == 1 then return 0 end " +
                "redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. ARGV[2], 1) " +
                "redis.call('HSET', KEYS[1], ARGV[1], ARGV[2]) " +
                "return 1",
                Long.class);
    }

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final DebateDocumentHelper helper;
    private final ObjectMapper objectMapper;

    public ReactionResponse addReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        helper.ensureLiveAccepted(debateId, userId);

        String userHashKey = USER_KEY_PREFIX + debateId + ":" + userId;
        String countsKey = COUNTS_KEY_PREFIX + debateId;
        String type = request.type().name();
        long ttl = redisProperties.getCache().getDebateTtlSeconds();
        Duration ttlDuration = Duration.ofSeconds(ttl);

        var pending = new PendingReaction("ADD", argumentId, userId, type, Instant.now());
        pushPending(debateId, pending, ttlDuration);

        Long result = redisTemplate.execute(ADD_REACTION_SCRIPT,
                List.of(userHashKey, countsKey), argumentId, type);
        if (result == null || result == 0) {
            throw new DuplicateReactionException();
        }

        redisTemplate.expire(countsKey, ttlDuration);
        redisTemplate.expire(userHashKey, ttlDuration);
        redisTemplate.opsForSet().add(USERS_KEY_PREFIX + debateId, userId.toString());
        redisTemplate.expire(USERS_KEY_PREFIX + debateId, ttlDuration);

        log.debug("Added reaction debateId={} argId={} userId={} type={}", debateId, argumentId, userId, type);
        return new ReactionResponse(argumentId, new UserInfo(userId, null, null, null, null), type, pending.createdAt());
    }

    public ReactionResponse updateReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        helper.ensureLiveAccepted(debateId, userId);

        String userHashKey = USER_KEY_PREFIX + debateId + ":" + userId;
        String currentType = (String) redisTemplate.opsForHash().get(userHashKey, argumentId);
        if (currentType == null) {
            throw new ReactionNotFoundException();
        }

        String newType = request.type().name();
        String countsKey = COUNTS_KEY_PREFIX + debateId;
        long ttl = redisProperties.getCache().getDebateTtlSeconds();

        var pending = new PendingReaction("UPDATE", argumentId, userId, newType, Instant.now());
        pushPending(debateId, pending, Duration.ofSeconds(ttl));

        redisTemplate.opsForHash().increment(countsKey, argumentId + ":" + currentType, -1);
        redisTemplate.opsForHash().increment(countsKey, argumentId + ":" + newType, 1);

        redisTemplate.opsForHash().put(userHashKey, argumentId, newType);

        log.debug("Updated reaction debateId={} argId={} userId={} {}->{}", debateId, argumentId, userId, currentType, newType);
        return new ReactionResponse(argumentId, new UserInfo(userId, null, null, null, null), newType, Instant.now());
    }

    public void deleteReaction(Integer debateId, String argumentId, Integer userId) {
        helper.ensureLiveAccepted(debateId, userId);

        String userHashKey = USER_KEY_PREFIX + debateId + ":" + userId;
        String currentType = (String) redisTemplate.opsForHash().get(userHashKey, argumentId);
        if (currentType == null) {
            throw new ReactionNotFoundException();
        }

        String countsKey = COUNTS_KEY_PREFIX + debateId;
        long ttl = redisProperties.getCache().getDebateTtlSeconds();

        var pending = new PendingReaction("DELETE", argumentId, userId, null, Instant.now());
        pushPending(debateId, pending, Duration.ofSeconds(ttl));

        redisTemplate.opsForHash().increment(countsKey, argumentId + ":" + currentType, -1);

        redisTemplate.opsForHash().delete(userHashKey, argumentId);

        if (redisTemplate.opsForHash().size(userHashKey) == 0) {
            redisTemplate.delete(userHashKey);
            redisTemplate.opsForSet().remove(USERS_KEY_PREFIX + debateId, userId.toString());
        }

        log.debug("Deleted reaction debateId={} argId={} userId={}", debateId, argumentId, userId);
    }

    public Map<String, Map<String, Integer>> getGroupedCounts(Integer debateId, List<String> argIds) {
        ReactionType[] types = ReactionType.values();
        List<Object> fields = new ArrayList<>();
        for (String argId : argIds) {
            for (ReactionType t : types) {
                fields.add(argId + ":" + t.name());
            }
        }
        List<Object> values = redisTemplate.opsForHash().multiGet(COUNTS_KEY_PREFIX + debateId, fields);
        if (values == null || values.isEmpty()) return Map.of();

        Map<String, Map<String, Integer>> result = new LinkedHashMap<>();
        int typeLen = types.length;
        for (int g = 0; g < argIds.size(); g++) {
            String argId = argIds.get(g);
            for (int t = 0; t < typeLen; t++) {
                Object val = values.get(g * typeLen + t);
                if (val == null) continue;
                result.computeIfAbsent(argId, k -> new LinkedHashMap<>())
                        .put(types[t].name(), Integer.parseInt(val.toString()));
            }
        }
        return result;
    }

    public List<PendingReaction> getPendingItems(Integer debateId) {
        List<Object> raw = redisTemplate.opsForList().range(PENDING_KEY_PREFIX + debateId, 0, -1);
        if (raw == null || raw.isEmpty()) return List.of();

        var items = new ArrayList<PendingReaction>();
        for (Object item : raw) {
            try {
                items.add(objectMapper.readValue(item.toString(), PendingReaction.class));
            } catch (Exception e) {
                log.error("Failed to deserialize pending reaction for debateId={}", debateId, e);
            }
        }
        return items;
    }

    public void clearPending(Integer debateId, long count) {
        if (count <= 0) return;
        redisTemplate.opsForList().trim(PENDING_KEY_PREFIX + debateId, count, -1);
    }

    public void deleteReactionKeys(Integer debateId) {
        var keys = new ArrayList<String>();
        keys.add(COUNTS_KEY_PREFIX + debateId);
        keys.add(PENDING_KEY_PREFIX + debateId);
        keys.add(USERS_KEY_PREFIX + debateId);

        var userIds = redisTemplate.opsForSet().members(USERS_KEY_PREFIX + debateId);
        if (userIds != null) {
            for (Object uid : userIds) {
                keys.add(USER_KEY_PREFIX + debateId + ":" + uid);
            }
        }
        redisTemplate.delete(keys);
        log.info("Deleted all reaction Redis keys for debateId={}", debateId);
    }

    private void pushPending(Integer debateId, PendingReaction pending, Duration ttl) {
        String json;
        try {
            json = objectMapper.writeValueAsString(pending);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize pending reaction for debateId=" + debateId, e);
        }
        redisTemplate.opsForList().rightPush(PENDING_KEY_PREFIX + debateId, json);
        redisTemplate.expire(PENDING_KEY_PREFIX + debateId, ttl);
    }
}
