package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateReactionDocument;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DebateReactionMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateReactionDocument save(DebateReactionDocument document) {
        return mongoTemplate.save(document);
    }

    public boolean existsByArgumentIdAndUserId(Integer debateId, String argumentId, Integer userId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId)
                .and("user.userId").is(userId));
        return mongoTemplate.exists(query, DebateReactionDocument.class);
    }

    public Optional<DebateReactionDocument> findByArgumentIdAndUserId(Integer debateId, String argumentId, Integer userId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId)
                .and("user.userId").is(userId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateReactionDocument.class));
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
}
