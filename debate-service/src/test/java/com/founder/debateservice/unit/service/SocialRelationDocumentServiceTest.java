package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.social.BlockRelationDocument;
import com.founder.debateservice.document.social.FollowRelationDocument;
import com.founder.debateservice.kafka.inbound.social.UserBlockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserFollowedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnblockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnfollowedEvent;
import com.founder.debateservice.mapper.social.SocialRelationMapper;
import com.founder.debateservice.repository.mongo.SocialRelationMongoRepository;
import com.founder.debateservice.service.document.SocialRelationDocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SocialRelationDocumentServiceTest {

    @Mock private SocialRelationMongoRepository repository;
    @Mock private SocialRelationMapper mapper;
    @InjectMocks private SocialRelationDocumentService service;

    private final Instant occurredAt = Instant.now();

    @Test
    void syncFollow_upsertsFollowProjection() {
        var event = new UserFollowedEvent(1, 2, occurredAt,
                "First", "Source", "source", "picture-1");
        var document = FollowRelationDocument.builder().sourceUserId(1).targetUserId(2)
                .occurredAt(occurredAt).build();
        when(mapper.toFollowDocument(event)).thenReturn(document);

        service.syncFollow(event);

        verify(repository).upsertFollow(document);
    }

    @Test
    void syncUnfollow_deletesFollowProjection() {
        var event = new UserUnfollowedEvent(1, 2, occurredAt,
                "First", "Source", "source", "picture-1");

        service.syncUnfollow(event);

        verify(repository).deleteFollow(1, 2);
    }

    @Test
    void syncBlock_upsertsBlockProjection() {
        var event = new UserBlockedEvent(1, 2, occurredAt,
                "First", "Source", "source", "picture-1");
        var document = BlockRelationDocument.builder().sourceUserId(1).targetUserId(2)
                .occurredAt(occurredAt).build();
        when(mapper.toBlockDocument(event)).thenReturn(document);

        service.syncBlock(event);

        verify(repository).upsertBlock(document);
    }

    @Test
    void syncUnblock_deletesBlockProjection() {
        var event = new UserUnblockedEvent(1, 2, occurredAt,
                "First", "Source", "source", "picture-1");

        service.syncUnblock(event);

        verify(repository).deleteBlock(1, 2);
    }
}
