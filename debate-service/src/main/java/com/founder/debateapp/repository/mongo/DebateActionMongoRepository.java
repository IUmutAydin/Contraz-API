package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.document.debate.embed.ArgumentItem;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DebateActionMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateActionDocument save(DebateActionDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<DebateActionDocument> findByDebateId(Integer debateId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateActionDocument.class));
    }

    public List<ArgumentItem> findRecentArguments(Integer debateId, int limit) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("arguments"),
                Aggregation.replaceRoot("arguments"),
                Aggregation.sort(Sort.by(Sort.Direction.DESC, "createdAt")),
                Aggregation.limit(limit),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt"))
        );
        var results = mongoTemplate.aggregate(agg, DebateActionDocument.class, ArgumentItem.class);
        return results.getMappedResults();
    }

    public List<ArgumentItem> findArgumentsBefore(Integer debateId, Instant cursor, int limit) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("arguments"),
                Aggregation.replaceRoot("arguments"),
                Aggregation.match(Criteria.where("createdAt").lt(cursor)),
                Aggregation.sort(Sort.by(Sort.Direction.DESC, "createdAt")),
                Aggregation.limit(limit),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt"))
        );
        var results = mongoTemplate.aggregate(agg, DebateActionDocument.class, ArgumentItem.class);
        return results.getMappedResults();
    }

    public List<ArgumentItem> findArgumentsAfter(Integer debateId, Instant cursor, int limit) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("arguments"),
                Aggregation.replaceRoot("arguments"),
                Aggregation.match(Criteria.where("createdAt").gt(cursor)),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt")),
                Aggregation.limit(limit)
        );
        var results = mongoTemplate.aggregate(agg, DebateActionDocument.class, ArgumentItem.class);
        return results.getMappedResults();
    }

    public boolean existsReaction(Integer debateId, String argumentId, Integer userId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId)
                .and("reactions").elemMatch(
                        new Criteria().andOperator(
                                Criteria.where("argumentId").is(argumentId),
                                Criteria.where("user.userId").is(userId)
                        )
                ));
        return mongoTemplate.exists(query, DebateActionDocument.class);
    }

    public Optional<ArgumentItem> findArgumentById(Integer debateId, String argumentId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("arguments"),
                Aggregation.replaceRoot("arguments"),
                Aggregation.match(Criteria.where("argumentId").is(argumentId))
        );
        var results = mongoTemplate.aggregate(agg, DebateActionDocument.class, ArgumentItem.class);
        return Optional.ofNullable(results.getUniqueMappedResult());
    }
}
