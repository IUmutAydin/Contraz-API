package com.founder.debateapp.service.access;

import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
import com.founder.debateapp.exception.error.participant.UserCannotBeInvitedException;
import com.founder.debateapp.repository.mongo.SocialRelationMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DebateBlockAccessGuard {

    private final SocialRelationMongoRepository socialRelationRepository;

    public void ensureAllowed(Integer requesterId, Integer creatorId) {
        if (isBlockedBetween(requesterId, creatorId)) {
            throw new DebateAccessDeniedException();
        }
    }

    public void ensureInviteAllowed(Integer requesterId, Integer targetId) {
        if (isBlockedBetween(requesterId, targetId)) {
            throw new UserCannotBeInvitedException();
        }
    }

    private boolean isBlockedBetween(Integer firstUserId, Integer secondUserId) {
        return firstUserId != null && secondUserId != null
                && socialRelationRepository.existsBlockBetween(firstUserId, secondUserId);
    }
}
