package com.founder.debateapp.repository;

import com.founder.debateapp.document.debate.DebateParticipantDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MongoDebateParticipantRepository extends MongoRepository<DebateParticipantDocument, String> {

    DebateParticipantDocument findBySessionDebateId(Integer debateId);
}
