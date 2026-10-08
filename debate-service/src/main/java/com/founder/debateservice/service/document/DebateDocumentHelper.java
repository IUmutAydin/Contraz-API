package com.founder.debateservice.service.document;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.access.DebateBlockAccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;

@Component
@RequiredArgsConstructor
public class DebateDocumentHelper {

    private final MongoUserProfileRepository userProfileRepository;
    private final DebateParticipantMongoRepository participantRepository;
    private final DocumentMapper documentMapper;
    private final SessionService sessionService;
    private final DebateBlockAccessGuard blockAccessGuard;
    private final ClubMembershipRepository clubMembershipRepository;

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
                .orElseThrow(() -> new ParticipantException(PARTICIPATION_REQUIRED));
        if (!"ACCEPTED".equals(participant.getStatus())) {
            throw new ParticipantException(PARTICIPATION_REQUIRED);
        }
        return participant;
    }

    public ParticipantItem ensureSideParticipant(Integer debateId, Integer userId) {
        var participant = ensureAccepted(debateId, userId);
        if ("OBSERVER".equals(participant.getSide())) {
            throw new ParticipantException(OBSERVER_ACTION_FORBIDDEN);
        }
        return participant;
    }

    public ParticipantItem ensureLiveSideParticipant(Integer debateId, Integer userId) {
        requireLive(debateId);
        return ensureSideParticipant(debateId, userId);
    }

    public ParticipantItem ensureLiveAccepted(Integer debateId, Integer userId) {
        requireLive(debateId);
        return ensureAccepted(debateId, userId);
    }

    private void requireLive(Integer debateId) {
        var session = sessionService.findByDebateIdOrThrow(debateId);
        if (!"LIVE".equals(session.getStatus())) {
            throw new DebateException(DEBATE_NOT_LIVE);
        }
    }

    private void checkReadAccess(DebateSessionDocument doc, Integer userId) {
        checkReadAccess(doc, userId, false);
    }

    private void checkReadAccess(DebateSessionDocument doc, Integer userId, boolean creatorIndependent) {
        var creatorId = doc.getCreator() == null ? null : doc.getCreator().getUserId();
        blockAccessGuard.ensureAllowed(userId, creatorId);
        if ("CLUB".equals(doc.getVisibility())) {
            var clubId = doc.getClub() == null ? null : doc.getClub().getClubId();
            if ((clubId == null || !clubMembershipRepository.existsByClubIdAndUserIdAndStatus(
                    clubId, userId, ClubMembershipStatus.ACCEPTED))
                    && !participantRepository.isParticipant(doc.getDebateId(), userId)) {
                throw new DebateException(DEBATE_ACCESS_FORBIDDEN);
            }
            return;
        }
        if (creatorIndependent && creatorId != null && creatorId.equals(userId)) return;
        if ("PUBLIC".equals(doc.getVisibility())) return;
        if ("INVITE_ONLY".equals(doc.getVisibility())) {
            if (!participantRepository.isParticipant(doc.getDebateId(), userId)) {
                throw new DebateException(DEBATE_ACCESS_FORBIDDEN);
            }
        }
    }

}
