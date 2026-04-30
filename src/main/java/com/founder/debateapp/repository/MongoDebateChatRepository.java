package com.founder.debateapp.repository;

import com.founder.debateapp.document.debate.DebateChatDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MongoDebateChatRepository extends MongoRepository<DebateChatDocument, String> {
    Optional<DebateChatDocument> findBySessionDebateId(Integer debateId);
}
