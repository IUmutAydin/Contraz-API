package com.founder.debateservice.repository.mongo;

import com.founder.debateservice.document.debate.DebateMessageDocument;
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
public class DebateMessageMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateMessageDocument save(DebateMessageDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<DebateMessageDocument> findByMessageId(Integer debateId, String messageId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("messageId").is(messageId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateMessageDocument.class));
    }

    public List<DebateMessageDocument> findByMessageIds(Integer debateId, Collection<String> messageIds) {
        if (messageIds.isEmpty()) return List.of();
        var aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)
                        .and("messageId").in(messageIds))
        );
        return mongoTemplate.aggregate(
                aggregation,
                DebateMessageDocument.class,
                DebateMessageDocument.class
        ).getMappedResults();
    }

    public List<DebateMessageDocument> findRecentMessages(Integer debateId, int limit) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("deleted").ne(true))
                .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                .limit(limit);
        var results = mongoTemplate.find(query, DebateMessageDocument.class);
        Collections.reverse(results);
        return results;
    }

    public List<DebateMessageDocument> findMessagesBefore(Integer debateId, Instant cursor, int limit) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("deleted").ne(true)
                .and("createdAt").lt(cursor))
                .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                .limit(limit);
        var results = mongoTemplate.find(query, DebateMessageDocument.class);
        Collections.reverse(results);
        return results;
    }

    public List<DebateMessageDocument> findMessagesAfter(Integer debateId, Instant cursor, int limit) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("deleted").ne(true)
                .and("createdAt").gt(cursor))
                .with(Sort.by(Sort.Direction.ASC, "createdAt"))
                .limit(limit);
        return mongoTemplate.find(query, DebateMessageDocument.class);
    }

    public void updateMessageContent(Integer debateId, String messageId, String content, Instant editedAt) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("messageId").is(messageId));
        mongoTemplate.updateFirst(query, new Update()
                .set("content", content)
                .set("editedAt", editedAt),
                DebateMessageDocument.class);
    }

    public void softDeleteMessage(Integer debateId, String messageId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("messageId").is(messageId));
        mongoTemplate.updateFirst(query, new Update()
                .set("deleted", true),
                DebateMessageDocument.class);
    }

    public void restoreMessage(Integer debateId, String messageId) {
        var query = Query.query(Criteria.where("session.debateId").is(debateId)
                .and("messageId").is(messageId));
        mongoTemplate.updateFirst(query, new Update()
                .set("deleted", false),
                DebateMessageDocument.class);
    }
}
