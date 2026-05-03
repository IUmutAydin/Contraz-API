package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DebateParticipantMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateParticipantDocument save(DebateParticipantDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<DebateParticipantDocument> findByDebateId(Integer debateId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateParticipantDocument.class));
    }

    public void ensureDocument(Integer debateId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        if (!mongoTemplate.exists(query, DebateParticipantDocument.class)) {
            mongoTemplate.save(DebateParticipantDocument.builder()
                    .session(com.founder.debateapp.document.debate.embed.SessionEmbed.builder()
                            .debateId(debateId).build())
                    .build());
        }
    }

    public void addParticipant(Integer debateId, ParticipantItem item) {
        ensureDocument(debateId);
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        mongoTemplate.updateFirst(query,
                new Update().pull("participants",
                        org.springframework.data.mongodb.core.query.Query.query(
                                Criteria.where("participantId").is(item.getParticipantId()))),
                DebateParticipantDocument.class);
        mongoTemplate.updateFirst(query,
                new Update().push("participants", item),
                DebateParticipantDocument.class);
    }

    public void updateParticipantStatus(Integer debateId, Integer participantId, String status) {
        var query = new Query(Criteria.where("session.debateId").is(debateId)
                .and("participants.participantId").is(participantId));
        mongoTemplate.updateFirst(query,
                new Update().set("participants.$.status", status),
                DebateParticipantDocument.class);
    }

    public void updateParticipantRole(Integer debateId, Integer participantId, String role) {
        var query = new Query(Criteria.where("session.debateId").is(debateId)
                .and("participants.participantId").is(participantId));
        mongoTemplate.updateFirst(query,
                new Update().set("participants.$.role", role),
                DebateParticipantDocument.class);
    }

    public void updateParticipantSide(Integer debateId, Integer participantId, String side) {
        var query = new Query(Criteria.where("session.debateId").is(debateId)
                .and("participants.participantId").is(participantId));
        mongoTemplate.updateFirst(query,
                new Update().set("participants.$.side", side),
                DebateParticipantDocument.class);
    }

    public void addEvent(Integer debateId, EventItem eventItem) {
        ensureDocument(debateId);
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        mongoTemplate.updateFirst(query,
                new Update().push("events", eventItem),
                DebateParticipantDocument.class);
    }

    public List<ParticipantItem> findParticipantsList(Integer debateId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("participants"),
                Aggregation.replaceRoot("participants"),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt"))
        );
        return mongoTemplate.aggregate(agg, DebateParticipantDocument.class, ParticipantItem.class)
                .getMappedResults();
    }

    public Page<ParticipantItem> findParticipants(Integer debateId, Pageable pageable) {
        return findParticipants(debateId, null, pageable);
    }

    public Page<ParticipantItem> findParticipants(Integer debateId, String status, Pageable pageable) {
        long total = countParticipants(debateId, status);
        if (total == 0) return new PageImpl<>(List.of(), pageable, 0);

        var aggBuilder = new java.util.ArrayList<AggregationOperation>();
        aggBuilder.add(Aggregation.match(Criteria.where("session.debateId").is(debateId)));
        aggBuilder.add(Aggregation.unwind("participants"));
        aggBuilder.add(Aggregation.replaceRoot("participants"));
        if (status != null) {
            aggBuilder.add(Aggregation.match(Criteria.where("status").is(status)));
        }
        aggBuilder.add(Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt")));
        aggBuilder.add(Aggregation.skip(pageable.getOffset()));
        aggBuilder.add(Aggregation.limit(pageable.getPageSize()));

        var results = mongoTemplate.aggregate(
                Aggregation.newAggregation(aggBuilder), DebateParticipantDocument.class, ParticipantItem.class);
        return new PageImpl<>(results.getMappedResults(), pageable, total);
    }

    public Optional<ParticipantItem> findActiveParticipant(Integer debateId, Integer userId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("participants"),
                Aggregation.replaceRoot("participants"),
                Aggregation.match(new Criteria().and("user.userId").is(userId)
                        .and("status").is("ACCEPTED")),
                Aggregation.limit(1)
        );
        var results = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, ParticipantItem.class);
        return Optional.ofNullable(results.getUniqueMappedResult());
    }

    public long countAcceptedParticipants(Integer debateId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("participants"),
                Aggregation.replaceRoot("participants"),
                Aggregation.match(Criteria.where("status").is("ACCEPTED")),
                Aggregation.count().as("total")
        );
        var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
        var doc = result.getUniqueMappedResult();
        return doc != null ? ((Number) doc.get("total")).longValue() : 0;
    }

    public boolean isParticipant(Integer debateId, Integer userId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        query.addCriteria(Criteria.where("participants").elemMatch(
                new Criteria().and("user.userId").is(userId)
                        .and("status").is("ACCEPTED")
        ));
        return mongoTemplate.exists(query, DebateParticipantDocument.class);
    }

    public boolean isInvited(Integer debateId, Integer userId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        query.addCriteria(Criteria.where("participants").elemMatch(
                new Criteria().and("user.userId").is(userId)
                        .orOperator(
                                Criteria.where("status").in("INVITED", "ACCEPTED"),
                                Criteria.where("role").is("CREATOR")
                        )
        ));
        return mongoTemplate.exists(query, DebateParticipantDocument.class);
    }

    private long countParticipants(Integer debateId) {
        return countParticipants(debateId, null);
    }

    private long countParticipants(Integer debateId, String status) {
        if (status == null) {
            var agg = Aggregation.newAggregation(
                    Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                    Aggregation.project().and("participants").size().as("total")
            );
            var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
            var doc = result.getUniqueMappedResult();
            return doc != null ? ((Number) doc.get("total")).longValue() : 0;
        }
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("participants"),
                Aggregation.replaceRoot("participants"),
                Aggregation.match(Criteria.where("status").is(status)),
                Aggregation.count().as("total")
        );
        var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
        var doc = result.getUniqueMappedResult();
        return doc != null ? ((Number) doc.get("total")).longValue() : 0;
    }
}
