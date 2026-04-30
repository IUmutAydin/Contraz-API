package com.founder.debateapp.repository;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MongoDebateSessionRepository extends MongoRepository<DebateSessionDocument, String> {
    Optional<DebateSessionDocument> findByDebateId(Integer debateId);
}
