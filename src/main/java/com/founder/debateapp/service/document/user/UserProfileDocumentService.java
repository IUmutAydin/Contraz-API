package com.founder.debateapp.service.document.user;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserProfileDocumentService {

    private final MongoUserProfileRepository repository;

    public UserProfileDocument findByUserId(Integer userId) {
        return repository.findByUserId(userId);
    }

    public void save(UserProfileDocument document) {
        repository.save(document);
    }
}
