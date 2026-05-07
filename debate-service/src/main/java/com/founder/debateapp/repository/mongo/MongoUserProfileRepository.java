package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.mongodb.client.result.UpdateResult;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoUserProfileRepository {

    private final MongoTemplate mongoTemplate;

    public UserProfileDocument save(UserProfileDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<UserProfileDocument> findByUserId(Integer userId) {
        var query = new Query(Criteria.where("userId").is(userId));
        return Optional.ofNullable(mongoTemplate.findOne(query, UserProfileDocument.class));
    }

    public void upsertByUserId(UserProfileDocument document) {
        var query = new Query(Criteria.where("userId").is(document.getUserId()));
        var update = new Update()
                .set("firstName", document.getFirstName())
                .set("lastName", document.getLastName())
                .set("userName", document.getUserName())
                .set("email", document.getEmail())
                .set("enabled", document.getEnabled())
                .set("updatedAt", document.getUpdatedAt());
        mongoTemplate.upsert(query, update, UserProfileDocument.class);
    }

    public void partialUpdate(Integer userId, String bio, String education,
                               String profilePictureUrl, String location) {
        var query = new Query(Criteria.where("userId").is(userId));
        var update = new Update();
        if (bio != null) update.set("bio", bio);
        if (education != null) update.set("education", education);
        if (profilePictureUrl != null) update.set("profilePictureUrl", profilePictureUrl);
        if (location != null) update.set("location", location);
        mongoTemplate.updateFirst(query, update, UserProfileDocument.class);
    }

    public void markDeleted(Integer userId) {
        var query = new Query(Criteria.where("userId").is(userId));
        var update = new Update()
                .set("deleted", true)
                .set("firstName", "[Deleted User]")
                .set("lastName", "")
                .set("userName", "[Deleted User]")
                .set("enabled", false);
        mongoTemplate.updateFirst(query, update, UserProfileDocument.class);
    }

    public void deleteByUserId(Integer userId) {
        var query = new Query(Criteria.where("userId").is(userId));
        mongoTemplate.remove(query, UserProfileDocument.class);
    }

    public void updateManyUserEmbed(String collectionName, Integer userId,
                                      String firstName, String lastName, String userName) {
        var query = new Query(Criteria.where("user.userId").is(userId));
        var update = new Update()
                .set("user.firstName", firstName)
                .set("user.lastName", lastName)
                .set("user.userName", userName);

        mongoTemplate.updateMulti(query, update, collectionName);
    }

    public void anonymizeUserEmbed(String collectionName, Integer userId) {
        var query = new Query(Criteria.where("user.userId").is(userId));
        var update = new Update()
                .set("user.firstName", "[Deleted User]")
                .set("user.lastName", "")
                .set("user.userName", "[Deleted User]");
        mongoTemplate.updateMulti(query, update, collectionName);
    }

    public void bulkUpdateUserEmbed(List<String> collectionNames, Integer userId,
                                     String firstName, String lastName, String userName) {
        var update = new Update()
                .set("user.firstName", firstName)
                .set("user.lastName", lastName)
                .set("user.userName", userName);
        for (String collection : collectionNames) {
            mongoTemplate.updateMulti(
                    new Query(Criteria.where("user.userId").is(userId)),
                    update, collection);
        }
    }

    public void bulkAnonymizeUserEmbed(List<String> collectionNames, Integer userId) {
        var update = new Update()
                .set("user.firstName", "[Deleted User]")
                .set("user.lastName", "")
                .set("user.userName", "[Deleted User]");
        for (String collection : collectionNames) {
            mongoTemplate.updateMulti(
                    new Query(Criteria.where("user.userId").is(userId)),
                    update, collection);
        }
    }
}
