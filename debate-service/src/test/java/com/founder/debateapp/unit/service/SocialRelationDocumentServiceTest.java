package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.social.BlockRelationDocument;
import com.founder.debateapp.document.social.FollowRelationDocument;
import com.founder.debateapp.kafka.inbound.UserBlockedEvent;
import com.founder.debateapp.kafka.inbound.UserFollowedEvent;
import com.founder.debateapp.kafka.inbound.UserUnblockedEvent;
import com.founder.debateapp.kafka.inbound.UserUnfollowedEvent;
import com.founder.debateapp.mapper.SocialRelationMapper;
import com.founder.debateapp.repository.mongo.SocialRelationMongoRepository;
import com.founder.debateapp.service.document.SocialRelationDocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SocialRelationDocumentServiceTest {

    @Mock private SocialRelationMongoRepository repository;
    @Mock private SocialRelationMapper mapper;
    @InjectMocks private SocialRelationDocumentService service;

    private final UUID eventId = UUID.randomUUID();
    private final Instant occurredAt = Instant.now();

    @Test
    void syncFollow_upsertsFollowProjection() {
        var event = new UserFollowedEvent(eventId, 1, 2, occurredAt);
        var document = FollowRelationDocument.builder().eventId(eventId.toString()).sourceUserId(1).targetUserId(2)
                .occurredAt(occurredAt).build();
        when(mapper.toFollowDocument(event)).thenReturn(document);

        service.syncFollow(event);

        verify(repository).upsertFollow(document);
    }

    @Test
    void syncUnfollow_deletesFollowProjection() {
        var event = new UserUnfollowedEvent(eventId, 1, 2, occurredAt);

        service.syncUnfollow(event);

        verify(repository).deleteFollow(1, 2);
    }

    @Test
    void syncBlock_upsertsBlockProjection() {
        var event = new UserBlockedEvent(eventId, 1, 2, occurredAt);
        var document = BlockRelationDocument.builder().eventId(eventId.toString()).sourceUserId(1).targetUserId(2)
                .occurredAt(occurredAt).build();
        when(mapper.toBlockDocument(event)).thenReturn(document);

        service.syncBlock(event);

        verify(repository).upsertBlock(document);
    }

    @Test
    void syncUnblock_deletesBlockProjection() {
        var event = new UserUnblockedEvent(eventId, 1, 2, occurredAt);

        service.syncUnblock(event);

        verify(repository).deleteBlock(1, 2);
    }
}
