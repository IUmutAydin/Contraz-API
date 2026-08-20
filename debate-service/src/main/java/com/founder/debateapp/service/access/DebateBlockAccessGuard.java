package com.founder.debateapp.service.access;

import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
import com.founder.debateapp.repository.mongo.SocialRelationMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DebateBlockAccessGuard {

    private final SocialRelationMongoRepository socialRelationRepository;

    public void ensureAllowed(Integer requesterId, Integer creatorId) {
        if (requesterId != null && creatorId != null
                && socialRelationRepository.existsBlockBetween(requesterId, creatorId)) {
            throw new DebateAccessDeniedException();
        }
    }
}
