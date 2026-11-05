package com.founder.debateservice.service.document;

import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.dto.response.debate.ReactionResponse;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateReactionMongoRepository;
import com.founder.debateservice.service.sync.reaction.ReactionKey;
import com.founder.debateservice.service.sync.reaction.TypeChange;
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

    public Map<String, String> findMyReactionTypesByArgumentIds(Integer debateId, List<String> argIds, Integer userId) {
        return repository.findMyReactionTypesByArgumentIds(debateId, argIds, userId);
    }

    public void save(DebateReactionDocument document) {
        repository.save(document);
    }

    public void delete(Integer debateId, String argumentId, Integer userId) {
        repository.deleteByArgumentIdAndUserId(debateId, argumentId, userId);
    }

    public void bulkSave(List<DebateReactionDocument> documents) {
        repository.bulkUpsert(documents);
    }

    public void bulkUpdateType(Integer debateId, List<TypeChange> changes) {
        repository.bulkUpdateType(debateId, changes);
    }

    public void bulkDelete(Integer debateId, List<ReactionKey> deletes) {
        repository.bulkDelete(debateId, deletes);
    }
}
