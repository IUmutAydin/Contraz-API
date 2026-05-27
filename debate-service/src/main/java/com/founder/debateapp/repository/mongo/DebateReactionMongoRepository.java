package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateReactionDocument;
import com.founder.debateapp.service.sync.reaction.PendingReaction;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class DebateReactionMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateReactionDocument save(DebateReactionDocument document) {
        return mongoTemplate.save(document);
    }

    public void updateReactionType(Integer debateId, String argumentId, Integer userId, String type) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId)
                .and("user.userId").is(userId));
        mongoTemplate.updateFirst(query, new Update().set("type", type), DebateReactionDocument.class);
    }

    public void deleteByArgumentIdAndUserId(Integer debateId, String argumentId, Integer userId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId)
                .and("user.userId").is(userId));
        mongoTemplate.remove(query, DebateReactionDocument.class);
    }

    public List<DebateReactionDocument> findReactionsByArgumentId(Integer debateId, String argumentId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId))
                .with(Sort.by(Sort.Direction.DESC, "createdAt"));
        return mongoTemplate.find(query, DebateReactionDocument.class);
    }

    public Map<String, Map<String, Integer>> findReactionCountsByArgumentIds(Integer debateId, List<String> argumentIds) {
        if (argumentIds == null || argumentIds.isEmpty()) return Map.of();
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)
                        .and("argumentId").in(argumentIds)),
                Aggregation.group("argumentId", "type").count().as("count")
        );
        var results = mongoTemplate.aggregate(agg, DebateReactionDocument.class, Document.class)
                .getMappedResults();

        Map<String, Map<String, Integer>> counts = new LinkedHashMap<>();
        for (var doc : results) {
            var id = doc.get("_id", Document.class);
            String argId = id.getString("argumentId");
            String type = id.getString("type");
            int count = ((Number) doc.get("count")).intValue();
            counts.computeIfAbsent(argId, k -> new LinkedHashMap<>()).put(type, count);
        }
        return counts;
    }

    public void bulkInsert(List<DebateReactionDocument> documents) {
        if (documents == null || documents.isEmpty()) return;
        var ops = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, DebateReactionDocument.class);
        for (var doc : documents) {
            ops.insert(doc);
        }
        ops.execute();
    }

    public void bulkUpdateType(Integer debateId, List<PendingReaction> updates) {
        if (updates == null || updates.isEmpty()) return;
        var ops = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, DebateReactionDocument.class);
        for (var u : updates) {
            var query = Query.query(Criteria.where("session.debateId").is(debateId)
                    .and("argumentId").is(u.argumentId())
                    .and("user.userId").is(u.userId()));
            ops.updateOne(query, new Update().set("type", u.type()));
        }
        ops.execute();
    }

    public void bulkDelete(Integer debateId, List<PendingReaction> deletes) {
        if (deletes == null || deletes.isEmpty()) return;
        var ops = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, DebateReactionDocument.class);
        for (var d : deletes) {
            var query = Query.query(Criteria.where("session.debateId").is(debateId)
                    .and("argumentId").is(d.argumentId())
                    .and("user.userId").is(d.userId()));
            ops.remove(query);
        }
        ops.execute();
    }
}
