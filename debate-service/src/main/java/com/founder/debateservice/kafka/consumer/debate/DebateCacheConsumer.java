package com.founder.debateservice.kafka.consumer.debate;

import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.mapper.cache.CacheMapper;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.DebateVoteCacheService;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantDeclinedEvent;
import com.founder.debateservice.event.participant.ParticipantInvitedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.vote.VoteCastEvent;
import com.founder.debateservice.event.vote.VoteClosedEvent;
import com.founder.debateservice.event.vote.VoteOpenedEvent;
import com.founder.debateservice.event.vote.MvpVoteCastEvent;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "debate-cache-sync", concurrency = "1")
public class DebateCacheConsumer {

    private final CacheMapper cacheMapper;
    private final DebateLiveCacheService liveCacheService;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateVoteCacheService voteCacheService;
    private final DebateMvpVoteCacheService mvpVoteCacheService;
    private final WsPublisher wsPublisher;

    @KafkaHandler
    public void handleDebateStarted(DebateStartedEvent event) {
        liveCacheService.cacheLiveDebate(cacheMapper.toLiveDebateDocument(event));
        participantCacheService.cacheParticipant(
                event.debateId(), event.creatorId(), "OBSERVER", "CREATOR", "ACCEPTED");
        participantCacheService.addParticipantToSet(event.debateId(), event.creatorId());
        log.info("Cached LIVE debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        if ("LIVE".equals(event.status())) {
            liveCacheService.cacheLiveDebate(cacheMapper.toLiveDebateDocument(event));
        }
        log.info("Refreshed LIVE debate cache id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedEvent event) {
        liveCacheService.invalidateDebate(event.debateId());
        log.info("Invalidated cache for completed debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedEvent event) {
        liveCacheService.invalidateDebate(event.debateId());
        log.info("Invalidated cache for depleted debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledEvent event) {
        liveCacheService.invalidateDebate(event.debateId());
        log.info("Invalidated cache for cancelled debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateDeleted(DebateDeletedEvent event) {
        liveCacheService.invalidateDebate(event.debateId());
        log.info("Invalidated cache for deleted debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleVoteCast(VoteCastEvent event) {
        if (event.previousSide() != null) {
            voteCacheService.decrementVote(event.debateId(), event.previousSide());
        }
        voteCacheService.incrementVote(event.debateId(), event.side());
        publishVoteSnapshot(event.debateId(), "VOTE_CAST");
        log.debug("Updated vote cache for debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleVoteOpened(VoteOpenedEvent event) {
        voteCacheService.cacheVoteStatus(event.debateId(), event.voteStatus(), event.voteEndsAt());
        log.info("Cached voteStatus=OPEN, voteEndsAt={} for debate id={}", event.voteEndsAt(), event.debateId());
    }

    @KafkaHandler
    public void handleVoteClosed(VoteClosedEvent event) {
        voteCacheService.cacheVoteStatus(event.debateId(), event.voteStatus(), null);
        publishVoteSnapshot(event.debateId(), "VOTE_CLOSED");
        publishMvpVoteSnapshot(event.debateId(), "MVP_VOTE_CLOSED");
        log.info("Cached voteStatus=COMPLETED for debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleMvpVoteCast(MvpVoteCastEvent event) {
        if (event.previousCandidateId() != null) {
            mvpVoteCacheService.decrementVote(event.debateId(), event.previousCandidateId());
        }
        mvpVoteCacheService.incrementVote(event.debateId(), event.candidateId());
        publishMvpVoteSnapshot(event.debateId(), "MVP_VOTE_CAST");
        log.debug("Updated MVP vote cache for debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
        participantCacheService.addParticipantToSet(event.debateId(), event.userId());
    }

    @KafkaHandler
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
    }

    @KafkaHandler
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
        participantCacheService.addParticipantToSet(event.debateId(), event.userId());
    }

    @KafkaHandler
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
    }

    @KafkaHandler
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
    }

    @KafkaHandler
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        participantCacheService.removeParticipant(event.debateId(), event.userId());
    }

    @KafkaHandler
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        participantCacheService.removeParticipant(event.debateId(), event.userId());
    }

    @KafkaHandler
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
    }

    @KafkaHandler
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
    }

    @KafkaHandler
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        participantCacheService.cacheParticipant(
                event.debateId(), event.userId(), event.side(), event.role(), event.status());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("DebateCacheConsumer: unknown event received: {}", event.getClass().getName());
    }

    private void publishVoteSnapshot(Integer debateId, String eventType) {
        var snapshot = voteCacheService.getCachedVoteCounts(debateId);
        if (snapshot != null) {
            wsPublisher.publishToDebate(debateId, eventType, snapshot);
        }
    }

    private void publishMvpVoteSnapshot(Integer debateId, String eventType) {
        var snapshot = mvpVoteCacheService.getCachedMvpVotes(debateId);
        if (snapshot != null) {
            wsPublisher.publishToDebate(debateId, eventType, snapshot);
        }
    }
}
