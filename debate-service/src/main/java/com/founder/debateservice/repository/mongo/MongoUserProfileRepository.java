package com.founder.debateservice.repository.mongo;

import com.founder.debateservice.document.user.UserProfileDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoUserProfileRepository {

    private enum EmbedTarget {
        MESSAGE("debate_messages", "user", "user.userId"),
        ARGUMENT("debate_arguments", "user", "user.userId"),
        REACTION("debate_reactions", "user", "user.userId"),
        SESSION("debate_sessions", "creator", "creator.userId"),
        PARTICIPANT("debate_participants", "participants.$.user", "participants.user.userId");

        final String collection;
        final String fieldPrefix;
        final String criteriaField;

        EmbedTarget(String collection, String fieldPrefix, String criteriaField) {
            this.collection = collection;
            this.fieldPrefix = fieldPrefix;
            this.criteriaField = criteriaField;
        }
    }

    private final MongoTemplate mongoTemplate;

    public Optional<UserProfileDocument> findByUserId(Integer userId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                new Query(Criteria.where("userId").is(userId)), UserProfileDocument.class));
    }

    public List<UserProfileDocument> findByUserIdIn(Collection<Integer> userIds) {
        return mongoTemplate.find(
                new Query(Criteria.where("userId").in(userIds)), UserProfileDocument.class);
    }

    public void upsertByUserId(UserProfileDocument document) {
        mongoTemplate.upsert(
                new Query(Criteria.where("userId").is(document.getUserId())),
                new Update()
                        .set("firstName", document.getFirstName())
                        .set("lastName", document.getLastName())
                        .set("userName", document.getUserName())
                        .set("email", document.getEmail())
                        .set("enabled", document.getEnabled())
                        .set("accountStatus", document.getAccountStatus())
                        .set("updatedAt", document.getUpdatedAt()),
                UserProfileDocument.class);
    }

    public boolean partialUpdate(Integer userId, String bio, String education,
                                 String profilePictureId, String location) {
        var update = new Update();
        if (bio != null) update.set("bio", bio);
        if (education != null) update.set("education", education);
        if (profilePictureId != null) update.set("profilePictureId", profilePictureId);
        if (location != null) update.set("location", location);
        return mongoTemplate.updateFirst(
                new Query(Criteria.where("userId").is(userId)), update, UserProfileDocument.class)
                .getMatchedCount() > 0;
    }

    public void markDeactivated(Integer userId) {
        mongoTemplate.updateFirst(
                new Query(Criteria.where("userId").is(userId)),
                new Update()
                        .set("accountStatus", "DEACTIVATED")
                        .set("firstName", "[Anonymous User]")
                        .set("lastName", "")
                        .set("userName", "[Anonymous User]")
                        .set("email", null)
                        .set("enabled", false)
                        .set("bio", null)
                        .set("education", null)
                        .set("profilePictureId", null)
                        .set("location", null),
                UserProfileDocument.class);
    }

    public boolean updateByUserId(UserProfileDocument document) {
        return mongoTemplate.updateFirst(
                new Query(Criteria.where("userId").is(document.getUserId())),
                new Update()
                        .set("firstName", document.getFirstName())
                        .set("lastName", document.getLastName())
                        .set("userName", document.getUserName())
                        .set("email", document.getEmail())
                        .set("enabled", document.getEnabled())
                        .set("accountStatus", document.getAccountStatus())
                        .set("updatedAt", document.getUpdatedAt()),
                UserProfileDocument.class)
                .getMatchedCount() > 0;
    }

    public boolean restoreProfile(Integer userId, String email, String firstName, String lastName,
                                  String userName, boolean enabled, String bio, String education,
                                  String profilePictureId, String location) {
        return mongoTemplate.updateFirst(
                new Query(Criteria.where("userId").is(userId)),
                new Update()
                        .set("accountStatus", "ACTIVE")
                        .set("email", email)
                        .set("firstName", firstName)
                        .set("lastName", lastName)
                        .set("userName", userName)
                        .set("enabled", enabled)
                        .set("bio", bio)
                        .set("education", education)
                        .set("profilePictureId", profilePictureId)
                        .set("location", location),
                UserProfileDocument.class)
                .getMatchedCount() > 0;
    }

    public void deleteByUserId(Integer userId) {
        mongoTemplate.remove(
                new Query(Criteria.where("userId").is(userId)), UserProfileDocument.class);
    }

    public void propagateUserUpdate(Integer userId, String firstName, String lastName, String userName) {
        for (var target : EmbedTarget.values()) {
            mongoTemplate.updateMulti(
                    new Query(Criteria.where(target.criteriaField).is(userId)),
                    new Update()
                            .set(target.fieldPrefix + ".firstName", firstName)
                            .set(target.fieldPrefix + ".lastName", lastName)
                            .set(target.fieldPrefix + ".userName", userName),
                    target.collection);
        }
    }

    public void propagateProfilePicture(Integer userId, String profilePictureId) {
        for (var target : EmbedTarget.values()) {
            mongoTemplate.updateMulti(
                    new Query(Criteria.where(target.criteriaField).is(userId)),
                    new Update().set(target.fieldPrefix + ".profilePictureId", profilePictureId),
                    target.collection);
        }
    }

    public void restoreAllEmbeds(Integer userId, String firstName, String lastName,
                                 String userName, String profilePictureId) {
        for (var target : EmbedTarget.values()) {
            mongoTemplate.updateMulti(
                    new Query(Criteria.where(target.criteriaField).is(userId)),
                    new Update()
                            .set(target.fieldPrefix + ".firstName", firstName)
                            .set(target.fieldPrefix + ".lastName", lastName)
                            .set(target.fieldPrefix + ".userName", userName)
                            .set(target.fieldPrefix + ".profilePictureId", profilePictureId),
                    target.collection);
        }
    }

    public void anonymizeAllEmbeds(Integer userId) {
        for (var target : EmbedTarget.values()) {
            var update = new Update()
                    .set(target.fieldPrefix + ".firstName", "[Anonymous User]")
                    .set(target.fieldPrefix + ".lastName", "")
                    .set(target.fieldPrefix + ".userName", "[Anonymous User]")
                    .set(target.fieldPrefix + ".profilePictureId", null);
            mongoTemplate.updateMulti(
                    new Query(Criteria.where(target.criteriaField).is(userId)),
                    update,
                    target.collection);
        }
    }

    public boolean isDeactivated(Integer userId) {
        var query = new Query(new Criteria().andOperator(
                Criteria.where("userId").is(userId),
                Criteria.where("accountStatus").is("DEACTIVATED")));
        return mongoTemplate.exists(query, UserProfileDocument.class);
    }
}
