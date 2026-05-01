package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ReactionItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class ReactionService {

    private final DebateActionMongoRepository repository;
    private final SessionService sessionService;
    private final ParticipantDocumentService participantDocumentService;
    private final DocumentMapper documentMapper;

    public ReactionResponse addReaction(Integer debateId, String argumentId, User user, ReactionRequest request) {
        var session = sessionService.findByDebateIdOrThrow(debateId);
        if (!"LIVE".equals(session.getStatus())) {
            throw new DebateNotLiveException();
        }
        var participant = participantDocumentService.findActiveParticipant(debateId, user.getId())
                .orElseThrow(NotParticipantException::new);
        if ("OBSERVER".equals(participant.getRole())) {
            throw new ObserverNotAllowedException();
        }

        var doc = repository.findByDebateId(debateId)
                .orElseGet(() -> repository.save(DebateActionDocument.builder()
                        .session(SessionEmbed.builder().debateId(debateId).build())
                        .build()));
        var reaction = ReactionItem.builder()
                .argumentId(argumentId)
                .user(documentMapper.toUserEmbed(user))
                .type(request.type().name())
                .createdAt(Instant.now())
                .build();
        doc.getReactions().add(reaction);
        repository.save(doc);
        return documentMapper.toReactionResponse(reaction);
    }
}
