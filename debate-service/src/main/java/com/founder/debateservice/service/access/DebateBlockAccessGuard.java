package com.founder.debateservice.service.access;

import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.repository.mongo.SocialRelationMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DebateBlockAccessGuard {

    private final SocialRelationMongoRepository socialRelationRepository;

    public void ensureAllowed(Integer requesterId, Integer creatorId) {
        if (isBlockedBetween(requesterId, creatorId)) {
            throw new DebateException(BusinessErrorCodes.DEBATE_ACCESS_FORBIDDEN);
        }
    }

    public void ensureInviteAllowed(Integer requesterId, Integer targetId) {
        if (isBlockedBetween(requesterId, targetId)) {
            throw new ParticipantException(BusinessErrorCodes.INVITATION_NOT_ALLOWED);
        }
    }

    private boolean isBlockedBetween(Integer firstUserId, Integer secondUserId) {
        return firstUserId != null && secondUserId != null
                && socialRelationRepository.existsBlockBetween(firstUserId, secondUserId);
    }
}
