package com.founder.debateservice.repository.mongo;

import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DebateParticipantMongoRepository {

    private final MongoTemplate mongoTemplate;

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

    public void updateParticipantStatusAndRole(Integer debateId, Integer participantId, String status, String role) {
        var nonCreatorQuery = new Query(Criteria.where("session.debateId").is(debateId)
                .and("participants").elemMatch(Criteria.where("participantId").is(participantId)
                        .and("role").ne(ParticipantRole.CREATOR.name())));
        var updateResult = mongoTemplate.updateFirst(nonCreatorQuery,
                new Update()
                        .set("participants.$.status", status)
                        .set("participants.$.role", role),
                DebateParticipantDocument.class);
        if (updateResult.getMatchedCount() == 0) {
            updateParticipantStatus(debateId, participantId, status);
        }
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

    public Page<ParticipantItem> findParticipants(Integer debateId, ParticipantStatus status,
                                                    List<ParticipantRole> roles, ParticipantSide side,
                                                    Pageable pageable) {
        long total = countParticipants(debateId, status, roles, side);
        if (total == 0) return new PageImpl<>(List.of(), pageable, 0);

        var aggBuilder = new ArrayList<AggregationOperation>();
        aggBuilder.add(Aggregation.match(Criteria.where("session.debateId").is(debateId)));
        aggBuilder.add(Aggregation.unwind("participants"));
        aggBuilder.add(Aggregation.replaceRoot("participants"));
        if (status != null) {
            aggBuilder.add(Aggregation.match(Criteria.where("status").is(status.name())));
        }
        if (roles != null && !roles.isEmpty()) {
            aggBuilder.add(Aggregation.match(Criteria.where("role").in(roles.stream().map(Enum::name).toList())));
        }
        if (side != null) {
            aggBuilder.add(Aggregation.match(Criteria.where("side").is(side.name())));
        }
        aggBuilder.add(Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt")));
        aggBuilder.add(Aggregation.skip(pageable.getOffset()));
        aggBuilder.add(Aggregation.limit(pageable.getPageSize()));

        var results = mongoTemplate.aggregate(
                Aggregation.newAggregation(aggBuilder), DebateParticipantDocument.class, ParticipantItem.class);
        return new org.springframework.data.domain.PageImpl<>(results.getMappedResults(), pageable, total);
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

    public Map<Integer, Integer> countAcceptedParticipantsBatch(List<Integer> debateIds) {
        if (debateIds == null || debateIds.isEmpty()) return Map.of();
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").in(debateIds)),
                Aggregation.unwind("participants"),
                Aggregation.match(Criteria.where("participants.status").is("ACCEPTED")),
                Aggregation.group("session.debateId").count().as("count")
        );
        var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
        var map = new java.util.HashMap<Integer, Integer>();
        for (var doc : result.getMappedResults()) {
            Integer debateId = doc.getInteger("_id");
            Integer count = doc.getInteger("count");
            if (debateId != null) map.put(debateId, count != null ? count : 0);
        }
        return map;
    }

    public Map<Integer, Integer> countAcceptedSideParticipantsBatch(List<Integer> debateIds) {
        if (debateIds == null || debateIds.isEmpty()) return Map.of();
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").in(debateIds)),
                Aggregation.unwind("participants"),
                Aggregation.match(new Criteria().andOperator(
                        Criteria.where("participants.status").is("ACCEPTED"),
                        Criteria.where("participants.side").ne("OBSERVER")
                )),
                Aggregation.group("session.debateId").count().as("count")
        );
        var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
        var map = new HashMap<Integer, Integer>();
        for (var doc : result.getMappedResults()) {
            Integer debateId = doc.getInteger("_id");
            Integer count = doc.getInteger("count");
            if (debateId != null) map.put(debateId, count != null ? count : 0);
        }
        return map;
    }

    public long countAcceptedSideParticipants(Integer debateId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("participants"),
                Aggregation.match(new Criteria().andOperator(
                        Criteria.where("participants.status").is("ACCEPTED"),
                        Criteria.where("participants.side").ne("OBSERVER")
                )),
                Aggregation.count().as("total")
        );
        var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
        var doc = result.getUniqueMappedResult();
        return doc != null ? ((Number) doc.get("total")).longValue() : 0;
    }

    public List<Integer> findDebateIdsByParticipantUserId(Integer userId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("participants.user.userId").is(userId)),
                Aggregation.unwind("participants"),
                Aggregation.match(new Criteria().andOperator(
                        Criteria.where("participants.user.userId").is(userId),
                        Criteria.where("participants.status").ne("PENDING"),
                        Criteria.where("participants.status").ne("DECLINED")
                )),
                Aggregation.group("session.debateId")
        );
        var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
        return result.getMappedResults().stream()
                .map(doc -> doc.getInteger("_id"))
                .toList();
    }

    public boolean isParticipant(Integer debateId, Integer userId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        query.addCriteria(Criteria.where("participants").elemMatch(
                new Criteria().and("user.userId").is(userId)
                        .and("status").is("ACCEPTED")
        ));
        return mongoTemplate.exists(query, DebateParticipantDocument.class);
    }

    private void ensureDocument(Integer debateId) {
        var query = new Query(Criteria.where("session.debateId").is(debateId));
        if (!mongoTemplate.exists(query, DebateParticipantDocument.class)) {
            mongoTemplate.save(DebateParticipantDocument.builder()
                    .session(com.founder.debateservice.document.debate.embed.SessionEmbed.builder()
                            .debateId(debateId).build())
                    .build());
        }
    }

    private long countParticipants(Integer debateId, ParticipantStatus status, List<ParticipantRole> roles, ParticipantSide side) {
        if (status == null && (roles == null || roles.isEmpty()) && side == null) {
            var agg = Aggregation.newAggregation(
                    Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                    Aggregation.project().and("participants").size().as("total")
            );
            var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
            var doc = result.getUniqueMappedResult();
            return doc != null ? ((Number) doc.get("total")).longValue() : 0;
        }
        var aggBuilder = new ArrayList<AggregationOperation>();
        aggBuilder.add(Aggregation.match(Criteria.where("session.debateId").is(debateId)));
        aggBuilder.add(Aggregation.unwind("participants"));
        aggBuilder.add(Aggregation.replaceRoot("participants"));
        if (status != null) {
            aggBuilder.add(Aggregation.match(Criteria.where("status").is(status.name())));
        }
        if (roles != null && !roles.isEmpty()) {
            aggBuilder.add(Aggregation.match(Criteria.where("role").in(roles.stream().map(Enum::name).toList())));
        }
        if (side != null) {
            aggBuilder.add(Aggregation.match(Criteria.where("side").is(side.name())));
        }
        aggBuilder.add(Aggregation.count().as("total"));
        var result = mongoTemplate.aggregate(
                Aggregation.newAggregation(aggBuilder), DebateParticipantDocument.class, Document.class);
        var doc = result.getUniqueMappedResult();
        return doc != null ? ((Number) doc.get("total")).longValue() : 0;
    }
}
