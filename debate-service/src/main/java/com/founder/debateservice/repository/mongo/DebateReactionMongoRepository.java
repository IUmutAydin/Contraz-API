package com.founder.debateservice.repository.mongo;

import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.service.sync.reaction.DebateReactionRow;
import com.founder.debateservice.service.sync.reaction.ReactionKey;
import com.founder.debateservice.service.sync.reaction.TypeChange;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.FindAndReplaceOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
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

    public Map<String, String> findMyReactionTypesByArgumentIds(Integer debateId, List<String> argumentIds, Integer userId) {
        if (argumentIds == null || argumentIds.isEmpty()) return Map.of();
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)
                        .and("argumentId").in(argumentIds)
                        .and("user.userId").is(userId)),
                Aggregation.group("argumentId").first("type").as("type")
        );
        var results = mongoTemplate.aggregate(agg, DebateReactionDocument.class, Document.class)
                .getMappedResults();

        Map<String, String> result = new LinkedHashMap<>();
        for (var doc : results) {
            String argId = doc.getString("_id");
            String type = doc.getString("type");
            if (argId == null || type == null) continue;
            result.put(argId, type);
        }
        return result;
    }

    public List<DebateReactionRow> findReactionRowsByDebate(Integer debateId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId));
        query.fields().include("argumentId").include("user.userId").include("type");
        var docs = mongoTemplate.find(query, Document.class,
                mongoTemplate.getCollectionName(DebateReactionDocument.class));

        var rows = new ArrayList<DebateReactionRow>();
        for (var doc : docs) {
            var user = doc.get("user", Document.class);
            rows.add(new DebateReactionRow(
                    doc.getString("argumentId"),
                    user == null ? null : user.getInteger("userId"),
                    doc.getString("type")));
        }
        return rows;
    }

    public void bulkUpsert(List<DebateReactionDocument> documents) {
        if (documents == null || documents.isEmpty()) return;
        var ops = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, DebateReactionDocument.class);
        for (var doc : documents) {
            var key = Query.query(Criteria.where("session.debateId").is(doc.getSession().getDebateId())
                    .and("argumentId").is(doc.getArgumentId())
                    .and("user.userId").is(doc.getUser().getUserId()));
            ops.replaceOne(key, doc, FindAndReplaceOptions.options().upsert());
        }
        ops.execute();
    }

    public void bulkUpdateType(Integer debateId, List<TypeChange> changes) {
        if (changes == null || changes.isEmpty()) return;
        var ops = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, DebateReactionDocument.class);
        for (var change : changes) {
            var query = Query.query(Criteria.where("session.debateId").is(debateId)
                    .and("argumentId").is(change.key().argumentId())
                    .and("user.userId").is(change.key().userId()));
            ops.updateOne(query, new Update().set("type", change.newType()));
        }
        ops.execute();
    }

    public void bulkDelete(Integer debateId, List<ReactionKey> deletes) {
        if (deletes == null || deletes.isEmpty()) return;
        var ops = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, DebateReactionDocument.class);
        for (var key : deletes) {
            var query = Query.query(Criteria.where("session.debateId").is(debateId)
                    .and("argumentId").is(key.argumentId())
                    .and("user.userId").is(key.userId()));
            ops.remove(query);
        }
        ops.execute();
    }
}
