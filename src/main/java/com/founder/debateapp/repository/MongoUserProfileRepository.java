package com.founder.debateapp.repository;

import com.founder.debateapp.document.user.UserProfileDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MongoUserProfileRepository extends MongoRepository<UserProfileDocument, String> {

    UserProfileDocument findByUserId(Integer userId);
}
