package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateChatDocument;
import com.founder.debateapp.document.debate.embed.MessageItem;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DebateChatMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateChatDocument save(DebateChatDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<DebateChatDocument> findByDebateId(Integer debateId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateChatDocument.class));
    }

    public List<MessageItem> findRecentMessages(Integer debateId, int limit) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("messages"),
                Aggregation.replaceRoot("messages"),
                Aggregation.match(Criteria.where("deleted").ne(true)),
                Aggregation.sort(Sort.by(Sort.Direction.DESC, "createdAt")),
                Aggregation.limit(limit),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt"))
        );
        var results = mongoTemplate.aggregate(agg, DebateChatDocument.class, MessageItem.class);
        return results.getMappedResults();
    }

    public List<MessageItem> findMessagesBefore(Integer debateId, Instant cursor, int limit) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("messages"),
                Aggregation.replaceRoot("messages"),
                Aggregation.match(Criteria.where("deleted").ne(true)),
                Aggregation.match(Criteria.where("createdAt").lt(cursor)),
                Aggregation.sort(Sort.by(Sort.Direction.DESC, "createdAt")),
                Aggregation.limit(limit),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt"))
        );
        var results = mongoTemplate.aggregate(agg, DebateChatDocument.class, MessageItem.class);
        return results.getMappedResults();
    }

    public List<MessageItem> findMessagesAfter(Integer debateId, Instant cursor, int limit) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("messages"),
                Aggregation.replaceRoot("messages"),
                Aggregation.match(Criteria.where("deleted").ne(true)),
                Aggregation.match(Criteria.where("createdAt").gt(cursor)),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt")),
                Aggregation.limit(limit)
        );
        var results = mongoTemplate.aggregate(agg, DebateChatDocument.class, MessageItem.class);
        return results.getMappedResults();
    }

    public Optional<MessageItem> findMessageById(Integer debateId, String messageId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("messages"),
                Aggregation.replaceRoot("messages"),
                Aggregation.match(Criteria.where("messageId").is(messageId))
        );
        var results = mongoTemplate.aggregate(agg, DebateChatDocument.class, MessageItem.class);
        return Optional.ofNullable(results.getUniqueMappedResult());
    }

    public void updateMessageContent(Integer debateId, String messageId, String content, Instant editedAt) {
        var query = new Query(Criteria.where("session.debateId").is(debateId)
                .and("messages.messageId").is(messageId));
        mongoTemplate.updateFirst(query, new Update()
                .set("messages.$.content", content)
                .set("messages.$.editedAt", editedAt),
                DebateChatDocument.class);
    }

    public void softDeleteMessage(Integer debateId, String messageId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId)
                .and("messages.messageId").is(messageId));
        mongoTemplate.updateFirst(query, new Update()
                .set("messages.$.deleted", true),
                DebateChatDocument.class);
    }
}
