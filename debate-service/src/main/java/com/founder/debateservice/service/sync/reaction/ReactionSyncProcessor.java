package com.founder.debateservice.service.sync.reaction;

import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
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
    private final MongoUserProfileRepository userProfileRepository;
    private final DocumentMapper documentMapper;

    public void finalFlush(Integer debateId) {
        var items = reactionCacheService.getPendingItems(debateId);
        if (items.isEmpty()) {
            reactionCacheService.deleteReactionKeys(debateId);
            log.info("No pending reactions for debateId={}, keys cleaned", debateId);
            return;
        }

        var userIds = items.stream()
                .map(PendingReaction::userId)
                .collect(Collectors.toSet());

        Map<Integer, UserEmbed> userEmbeds = resolveUserEmbeds(userIds);

        List<DebateReactionDocument> inserts = new ArrayList<>();
        List<PendingReaction> updates = new ArrayList<>();
        List<PendingReaction> deletes = new ArrayList<>();

        for (var item : items) {
            switch (item.operation()) {
                case "ADD" -> {
                    var userEmbed = userEmbeds.getOrDefault(item.userId(),
                            UserEmbed.builder().userId(item.userId()).build());
                    inserts.add(DebateReactionDocument.builder()
                            .argumentId(item.argumentId())
                            .session(SessionEmbed.builder().debateId(debateId).build())
                            .user(userEmbed)
                            .type(item.type())
                            .createdAt(item.createdAt())
                            .build());
                }
                case "UPDATE" -> updates.add(item);
                case "DELETE" -> deletes.add(item);
                default -> log.warn("Unknown pending reaction operation: {}", item.operation());
            }
        }

        if (!inserts.isEmpty()) reactionService.bulkSave(inserts);
        if (!updates.isEmpty()) reactionService.bulkUpdateType(debateId, updates);
        if (!deletes.isEmpty()) reactionService.bulkDelete(debateId, deletes);

        reactionCacheService.clearPending(debateId, items.size());
        reactionCacheService.deleteReactionKeys(debateId);
        log.info("Flushed {} reactions for debateId={} ({}A {}U {}D)",
                items.size(), debateId, inserts.size(), updates.size(), deletes.size());
    }

    private Map<Integer, UserEmbed> resolveUserEmbeds(Set<Integer> userIds) {
        var profiles = userProfileRepository.findByUserIdIn(userIds);
        return profiles.stream()
                .collect(Collectors.toMap(
                        UserProfileDocument::getUserId,
                        documentMapper::toUserEmbed,
                        (a, b) -> a));
    }
}
