package com.founder.debateapp.repository;

import com.founder.debateapp.document.debate.DebateActionDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MongoDebateActionRepository extends MongoRepository<DebateActionDocument, String> {
    Optional<DebateActionDocument> findBySessionDebateId(Integer debateId);
}
