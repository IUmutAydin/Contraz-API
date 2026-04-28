package com.founder.debateapp.repository;

import com.founder.debateapp.document.debate.DebateChatDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MongoDebateChatRepository extends MongoRepository<DebateChatDocument, String> {

    DebateChatDocument findBySessionDebateId(Integer debateId);
}
