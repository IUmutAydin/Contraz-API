package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.exception.error.debate.ObserverNotAllowedException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.access.DebateBlockAccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DebateDocumentHelper {

    private final MongoUserProfileRepository userProfileRepository;
    private final DebateParticipantMongoRepository participantRepository;
    private final DocumentMapper documentMapper;
    private final SessionService sessionService;
    private final DebateBlockAccessGuard blockAccessGuard;

    public UserEmbed resolveUserEmbed(Integer userId) {
        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile != null) {
            return documentMapper.toUserEmbed(profile);
        }
        return UserEmbed.builder().userId(userId).build();
    }

    public void ensureReadAccess(Integer debateId, Integer userId) {
        var doc = sessionService.findByDebateIdOrThrow(debateId);
        checkReadAccess(doc, userId);
    }

    public void ensureRoomReadAccess(Integer debateId, Integer userId) {
        var doc = sessionService.findByDebateIdOrThrow(debateId);
        checkReadAccess(doc, userId, true);
    }

    public DebateSessionDocument findForRead(Integer debateId, Integer userId) {
        var doc = sessionService.findByDebateIdOrThrow(debateId);
        checkReadAccess(doc, userId);
        return doc;
    }

    public DebateSessionDocument findForRoomRead(Integer debateId, Integer userId) {
        var doc = sessionService.findByDebateIdOrThrow(debateId);
        checkReadAccess(doc, userId, true);
        return doc;
    }

    public ParticipantItem ensureAccepted(Integer debateId, Integer userId) {
        var participant = participantRepository.findActiveParticipant(debateId, userId)
                .orElseThrow(NotParticipantException::new);
        if (!"ACCEPTED".equals(participant.getStatus())) {
            throw new NotParticipantException();
        }
        return participant;
    }

    public ParticipantItem ensureSideParticipant(Integer debateId, Integer userId) {
        var participant = ensureAccepted(debateId, userId);
        if ("OBSERVER".equals(participant.getSide())) {
            throw new ObserverNotAllowedException();
        }
        return participant;
    }

    public ParticipantItem ensureLiveAccepted(Integer debateId, Integer userId) {
        requireLive(debateId);
        return ensureAccepted(debateId, userId);
    }

    public ParticipantItem ensureLiveSideParticipant(Integer debateId, Integer userId) {
        requireLive(debateId);
        return ensureSideParticipant(debateId, userId);
    }

    private void requireLive(Integer debateId) {
        var session = sessionService.findByDebateIdOrThrow(debateId);
        if (!"LIVE".equals(session.getStatus())) {
            throw new DebateNotLiveException();
        }
    }

    private void checkReadAccess(DebateSessionDocument doc, Integer userId) {
        checkReadAccess(doc, userId, false);
    }

    private void checkReadAccess(DebateSessionDocument doc, Integer userId, boolean creatorIndependent) {
        var creatorId = doc.getCreator() == null ? null : doc.getCreator().getUserId();
        blockAccessGuard.ensureAllowed(userId, creatorId);
        if (creatorIndependent && creatorId != null && creatorId.equals(userId)) return;
        if ("PUBLIC".equals(doc.getVisibility())) return;
        if ("INVITE_ONLY".equals(doc.getVisibility())) {
            if (!participantRepository.isParticipant(doc.getDebateId(), userId)) {
                throw new DebateAccessDeniedException();
            }
        }
    }
}
