package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.social.BlockRelationDocument;
import com.founder.debateapp.document.social.FollowRelationDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class SocialRelationMongoRepository {

    private final MongoTemplate mongoTemplate;

    public void upsertFollow(FollowRelationDocument document) {
        mongoTemplate.upsert(
                relationQuery(document.getSourceUserId(), document.getTargetUserId()),
                relationUpdate(document.getSourceUserId(), document.getTargetUserId(),
                        document.getEventId(), document.getOccurredAt()),
                FollowRelationDocument.class);
    }

    public void upsertBlock(BlockRelationDocument document) {
        mongoTemplate.upsert(
                relationQuery(document.getSourceUserId(), document.getTargetUserId()),
                relationUpdate(document.getSourceUserId(), document.getTargetUserId(),
                        document.getEventId(), document.getOccurredAt()),
                BlockRelationDocument.class);
    }

    public void deleteFollow(Integer sourceUserId, Integer targetUserId) {
        mongoTemplate.remove(relationQuery(sourceUserId, targetUserId), FollowRelationDocument.class);
    }

    public void deleteBlock(Integer sourceUserId, Integer targetUserId) {
        mongoTemplate.remove(relationQuery(sourceUserId, targetUserId), BlockRelationDocument.class);
    }

    public boolean existsBlockBetween(Integer firstUserId, Integer secondUserId) {
        var query = new Query(new Criteria().orOperator(
                relationCriteria(firstUserId, secondUserId),
                relationCriteria(secondUserId, firstUserId)));
        return mongoTemplate.exists(query, BlockRelationDocument.class);
    }

    public Set<Integer> findBlockedUserIds(Integer userId) {
        var blockedUserIds = new HashSet<Integer>();
        blockedUserIds.addAll(mongoTemplate.query(BlockRelationDocument.class)
                .distinct("targetUserId")
                .matching(new Query(Criteria.where("sourceUserId").is(userId)))
                .as(Integer.class)
                .all());
        blockedUserIds.addAll(mongoTemplate.query(BlockRelationDocument.class)
                .distinct("sourceUserId")
                .matching(new Query(Criteria.where("targetUserId").is(userId)))
                .as(Integer.class)
                .all());
        return blockedUserIds;
    }

    private Query relationQuery(Integer sourceUserId, Integer targetUserId) {
        return new Query(relationCriteria(sourceUserId, targetUserId));
    }

    private Criteria relationCriteria(Integer sourceUserId, Integer targetUserId) {
        return Criteria.where("sourceUserId").is(sourceUserId)
                .and("targetUserId").is(targetUserId);
    }

    private Update relationUpdate(Integer sourceUserId, Integer targetUserId,
                                  String eventId, java.time.Instant occurredAt) {
        return new Update()
                .setOnInsert("sourceUserId", sourceUserId)
                .setOnInsert("targetUserId", targetUserId)
                .set("eventId", eventId)
                .set("occurredAt", occurredAt);
    }
}
