package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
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

    public Page<ParticipantItem> findParticipants(Integer debateId, Pageable pageable) {
        long total = countParticipants(debateId);
        if (total == 0) return new PageImpl<>(List.of(), pageable, 0);

        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("participants"),
                Aggregation.replaceRoot("participants"),
                Aggregation.sort(Sort.by(Sort.Direction.ASC, "createdAt")),
                Aggregation.skip(pageable.getOffset()),
                Aggregation.limit(pageable.getPageSize())
        );
        var results = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, ParticipantItem.class);
        return new PageImpl<>(results.getMappedResults(), pageable, total);
    }

    public Optional<ParticipantItem> findActiveParticipant(Integer debateId, Integer userId) {
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.unwind("participants"),
                Aggregation.replaceRoot("participants"),
                Aggregation.match(new Criteria().and("user.userId").is(userId)
                        .orOperator(
                                Criteria.where("status").is("ACCEPTED"),
                                Criteria.where("role").is("CREATOR")
                        )),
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
                Aggregation.match(new Criteria().orOperator(
                        Criteria.where("status").is("ACCEPTED"),
                        Criteria.where("role").is("CREATOR")
                )),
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
                        .orOperator(
                                Criteria.where("status").is("ACCEPTED"),
                                Criteria.where("role").is("CREATOR")
                        )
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
        var agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("session.debateId").is(debateId)),
                Aggregation.project().and("participants").size().as("total")
        );
        var result = mongoTemplate.aggregate(agg, DebateParticipantDocument.class, Document.class);
        var doc = result.getUniqueMappedResult();
        return doc != null ? ((Number) doc.get("total")).longValue() : 0;
    }
}
