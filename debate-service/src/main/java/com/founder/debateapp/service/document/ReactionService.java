package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ReactionItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.exception.error.debate.DuplicateReactionException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReactionService {

    private final DebateActionMongoRepository repository;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;

    public ReactionResponse addReaction(Integer debateId, String argumentId, Integer userId, ReactionRequest request) {
        helper.requireLive(debateId);
        helper.requireAcceptedParticipant(debateId, userId);
        var userEmbed = helper.resolveUserEmbed(userId);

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

    public List<ReactionResponse> getReactionsByArgument(Integer debateId, String argumentId, Integer userId) {
        helper.requireAcceptedForRead(debateId, userId);
        var reactions = repository.findReactionsByArgumentId(debateId, argumentId);
        return reactions.stream().map(documentMapper::toReactionResponse).toList();
    }

    public Map<String, Integer> getReactionCountsByArgument(Integer debateId, String argumentId, Integer userId) {
        helper.requireAcceptedForRead(debateId, userId);
        return repository.findReactionCountsByArgumentId(debateId, argumentId);
    }
}
