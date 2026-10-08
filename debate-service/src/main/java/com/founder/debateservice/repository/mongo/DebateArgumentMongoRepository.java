package com.founder.debateservice.repository.mongo;

import com.founder.debateservice.document.debate.DebateArgumentDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DebateArgumentMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateArgumentDocument save(DebateArgumentDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<DebateArgumentDocument> findByArgumentId(Integer debateId, String argumentId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateArgumentDocument.class));
    }

    public List<DebateArgumentDocument> findByArgumentIds(Integer debateId, Collection<String> argumentIds) {
        if (argumentIds.isEmpty()) return List.of();
        var aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)
                        .and("argumentId").in(argumentIds))
        );
        return mongoTemplate.aggregate(
                aggregation,
                DebateArgumentDocument.class,
                DebateArgumentDocument.class
        ).getMappedResults();
    }

    public List<DebateArgumentDocument> findRecentArguments(Integer debateId, int limit) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("deleted").ne(true))
                .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                .limit(limit);
        var results = mongoTemplate.find(query, DebateArgumentDocument.class);
        Collections.reverse(results);
        return results;
    }

    public List<DebateArgumentDocument> findArgumentsBefore(Integer debateId, Instant cursor, int limit) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("deleted").ne(true)
                .and("createdAt").lt(cursor))
                .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                .limit(limit);
        var results = mongoTemplate.find(query, DebateArgumentDocument.class);
        Collections.reverse(results);
        return results;
    }

    public List<DebateArgumentDocument> findArgumentsAfter(Integer debateId, Instant cursor, int limit) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("deleted").ne(true)
                .and("createdAt").gt(cursor))
                .with(Sort.by(Sort.Direction.ASC, "createdAt"))
                .limit(limit);
        return mongoTemplate.find(query, DebateArgumentDocument.class);
    }

    public void updateArgumentContent(Integer debateId, String argumentId, String content, Instant updatedAt) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId));
        mongoTemplate.updateFirst(query, new Update()
                .set("content", content)
                .set("updatedAt", updatedAt),
                DebateArgumentDocument.class);
    }

    public void softDeleteArgument(Integer debateId, String argumentId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId));
        mongoTemplate.updateFirst(query, new Update()
                .set("deleted", true),
                DebateArgumentDocument.class);
    }

    public void restoreArgument(Integer debateId, String argumentId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId));
        mongoTemplate.updateFirst(query, new Update()
                .set("deleted", false),
                DebateArgumentDocument.class);
    }
}
