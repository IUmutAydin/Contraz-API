package com.founder.debateapp.seeder;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.service.document.debate.SessionService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
@Order(2)
public class RedisSeeder implements ApplicationRunner {

    private final SessionService sessionService;
    private final ParticipantDocumentService participantDocumentService;
    private final DebateCacheService debateCacheService;
    private final UserProfileCacheService userProfileCacheService;

    @Override
    public void run(ApplicationArguments args) {
        log.info("[RedisSeeder] Starting...");

        seedLiveDebateCache();
        seedParticipantCache();
        seedVoteCache();
        seedProfileCache();

        log.info("[RedisSeeder] Completed.");
    }

    private void seedLiveDebateCache() {
        List<DebateSessionDocument> liveDebates = sessionService.findLiveDebates();
        if (liveDebates.isEmpty()) {
            log.info("[RedisSeeder] No LIVE debates found, skipping debate cache.");
            return;
        }
        debateCacheService.warmUp(liveDebates);
        log.info("[RedisSeeder] Cached {} LIVE debates.", liveDebates.size());
    }

    private void seedParticipantCache() {
        List<DebateSessionDocument> liveDebates = sessionService.findLiveDebates();
        int count = 0;
        for (DebateSessionDocument debate : liveDebates) {
            var participants = participantDocumentService.getParticipants(debate.getDebateId());
            for (ParticipantItem p : participants) {
                debateCacheService.cacheParticipant(
                        debate.getDebateId(),
                        p.getUser().getUserId(),
                        p.getSide(),
                        p.getRole(),
                        p.getStatus()
                );
                if ("ACCEPTED".equals(p.getStatus())) {
                    debateCacheService.addParticipantToSet(debate.getDebateId(), p.getUser().getUserId());
                }
                count++;
            }
        }
        log.info("[RedisSeeder] Cached {} participants for {} LIVE debates.", count, liveDebates.size());
    }

    private void seedVoteCache() {
        List<DebateSessionDocument> liveDebates = sessionService.findLiveDebates();
        for (DebateSessionDocument debate : liveDebates) {
            debateCacheService.incrementVote(debate.getDebateId(), "FOR");
            debateCacheService.incrementVote(debate.getDebateId(), "FOR");
            debateCacheService.incrementVote(debate.getDebateId(), "AGAINST");
        }
        log.info("[RedisSeeder] Seeded sample votes for {} LIVE debates.", liveDebates.size());
    }

    private void seedProfileCache() {
        List<DebateSessionDocument> liveDebates = sessionService.findLiveDebates();
        for (DebateSessionDocument debate : liveDebates) {
            var creator = debate.getCreator();
            if (!userProfileCacheService.isCached(creator.getUserId())) {
                userProfileCacheService.cacheProfile(CachedUserProfile.builder()
                        .userId(creator.getUserId())
                        .username(creator.getUserName())
                        .firstName(creator.getFirstName())
                        .lastName(creator.getLastName())
                        .build());
            }
        }
        log.info("[RedisSeeder] Seeded profile cache for LIVE debate creators.");
    }
}
