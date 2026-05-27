package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateReactionDocument;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateReactionMongoRepository;
import com.founder.debateapp.service.sync.reaction.PendingReaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReactionService {

    private final DebateReactionMongoRepository repository;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;

    public List<ReactionResponse> getReactionsByArgument(Integer debateId, String argumentId, Integer userId) {
        helper.ensureReadAccess(debateId, userId);
        var reactions = repository.findReactionsByArgumentId(debateId, argumentId);
        return reactions.stream().map(documentMapper::toReactionResponse).toList();
    }

    public Map<String, Map<String, Integer>> findReactionCountsByArgumentIds(Integer debateId, List<String> argIds) {
        return repository.findReactionCountsByArgumentIds(debateId, argIds);
    }

    public void save(DebateReactionDocument document) {
        repository.save(document);
    }

    public void updateType(Integer debateId, String argumentId, Integer userId, String type) {
        repository.updateReactionType(debateId, argumentId, userId, type);
    }

    public void delete(Integer debateId, String argumentId, Integer userId) {
        repository.deleteByArgumentIdAndUserId(debateId, argumentId, userId);
    }

    public void bulkSave(List<DebateReactionDocument> documents) {
        repository.bulkInsert(documents);
    }

    public void bulkUpdateType(Integer debateId, List<PendingReaction> updates) {
        repository.bulkUpdateType(debateId, updates);
    }

    public void bulkDelete(Integer debateId, List<PendingReaction> deletes) {
        repository.bulkDelete(debateId, deletes);
    }
}
