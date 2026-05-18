package com.founder.debateapp.service.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.embed.UserEmbed;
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

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisProperties redisProperties;
    private final DebateDocumentHelper helper;
    private final ObjectMapper objectMapper;

    public ReactionResponse addReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        helper.requireLive(debateId);
        helper.requireAcceptedParticipant(debateId, userId);
        var userEmbed = helper.resolveUserEmbed(userId);

        String userHashKey = USER_KEY_PREFIX + debateId + ":" + userId;
        if (redisTemplate.opsForHash().hasKey(userHashKey, argumentId)) {
            throw new DuplicateReactionException();
        }

        String type = request.type().name();
        String countsKey = COUNTS_KEY_PREFIX + debateId;
        long ttl = redisProperties.getCache().getDebateTtlSeconds();
        Duration ttlDuration = Duration.ofSeconds(ttl);

        var pending = new PendingReaction("ADD", argumentId, userId, type, Instant.now());
        pushPending(debateId, pending, ttlDuration);

        redisTemplate.opsForHash().increment(countsKey, argumentId + ":" + type, 1);
        redisTemplate.expire(countsKey, ttlDuration);

        redisTemplate.opsForHash().put(userHashKey, argumentId, type);
        redisTemplate.expire(userHashKey, ttlDuration);

        redisTemplate.opsForSet().add(USERS_KEY_PREFIX + debateId, userId.toString());
        redisTemplate.expire(USERS_KEY_PREFIX + debateId, ttlDuration);

        log.debug("Added reaction debateId={} argId={} userId={} type={}", debateId, argumentId, userId, type);
        return new ReactionResponse(argumentId, toUserInfo(userEmbed), type, pending.createdAt());
    }

    public ReactionResponse updateReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        helper.requireLive(debateId);
        helper.requireAcceptedParticipant(debateId, userId);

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

        var userEmbed = helper.resolveUserEmbed(userId);
        log.debug("Updated reaction debateId={} argId={} userId={} {}->{}", debateId, argumentId, userId, currentType, newType);
        return new ReactionResponse(argumentId, toUserInfo(userEmbed), newType, Instant.now());
    }

    public void deleteReaction(Integer debateId, String argumentId, Integer userId) {
        helper.requireLive(debateId);
        helper.requireAcceptedParticipant(debateId, userId);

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
        Map<Object, Object> raw = redisTemplate.opsForHash().entries(COUNTS_KEY_PREFIX + debateId);
        if (raw.isEmpty()) return Map.of();

        Map<String, Map<String, Integer>> result = new LinkedHashMap<>();
        Set<String> argIdSet = new HashSet<>(argIds);
        for (var entry : raw.entrySet()) {
            String field = entry.getKey().toString();
            int colonIdx = field.indexOf(':');
            if (colonIdx < 0) continue;
            String argId = field.substring(0, colonIdx);
            if (!argIdSet.contains(argId)) continue;
            String type = field.substring(colonIdx + 1);
            int count = Integer.parseInt(entry.getValue().toString());
            result.computeIfAbsent(argId, k -> new LinkedHashMap<>()).put(type, count);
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
        var userIds = redisTemplate.opsForSet().members(USERS_KEY_PREFIX + debateId);
        if (userIds != null) {
            for (Object uid : userIds) {
                redisTemplate.delete(USER_KEY_PREFIX + debateId + ":" + uid);
            }
        }
        redisTemplate.delete(COUNTS_KEY_PREFIX + debateId);
        redisTemplate.delete(PENDING_KEY_PREFIX + debateId);
        redisTemplate.delete(USERS_KEY_PREFIX + debateId);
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

    private UserInfo toUserInfo(UserEmbed embed) {
        return new UserInfo(
                embed.getUserId(),
                embed.getFirstName(),
                embed.getLastName(),
                embed.getUserName(),
                embed.getProfilePictureId());
    }
}
