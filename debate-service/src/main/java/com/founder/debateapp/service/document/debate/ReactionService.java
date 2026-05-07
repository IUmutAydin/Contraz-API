package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ReactionItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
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
    private final MongoUserProfileRepository userProfileRepository;

    public ReactionResponse addReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        var session = sessionService.findByDebateIdOrThrow(debateId);
        if (!"LIVE".equals(session.getStatus())) {
            throw new DebateNotLiveException();
        }
        var participant = participantDocumentService.requireAcceptedParticipant(debateId, userId);
        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        var userEmbed = profile != null ? documentMapper.toUserEmbed(profile) : UserEmbed.builder().userId(userId).build();

        var doc = repository.findByDebateId(debateId)
                .orElseGet(() -> repository.save(DebateActionDocument.builder()
                        .session(SessionEmbed.builder().debateId(debateId).build())
                        .build()));

        if (repository.existsReaction(debateId, argumentId, userId)) {
            throw new DuplicateReactionException();
        }

        var reaction = ReactionItem.builder()
                .argumentId(argumentId)
                .user(userEmbed)
                .type(request.type().name())
                .createdAt(Instant.now())
                .build();
        doc.getReactions().add(reaction);
        repository.save(doc);
        return documentMapper.toReactionResponse(reaction);
    }
}
