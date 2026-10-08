package com.founder.debateservice.service.document;

import com.founder.debateservice.kafka.inbound.social.UserBlockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserFollowedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnblockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnfollowedEvent;
import com.founder.debateservice.mapper.social.SocialRelationMapper;
import com.founder.debateservice.repository.mongo.SocialRelationMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SocialRelationDocumentService {

    private final SocialRelationMongoRepository repository;
    private final SocialRelationMapper mapper;

    public void syncFollow(UserFollowedEvent event) {
        repository.upsertFollow(mapper.toFollowDocument(event));
    }

    public void syncUnfollow(UserUnfollowedEvent event) {
        repository.deleteFollow(event.sourceUserId(), event.targetUserId());
    }

    public void syncBlock(UserBlockedEvent event) {
        repository.upsertBlock(mapper.toBlockDocument(event));
    }

    public void syncUnblock(UserUnblockedEvent event) {
        repository.deleteBlock(event.sourceUserId(), event.targetUserId());
    }
}
