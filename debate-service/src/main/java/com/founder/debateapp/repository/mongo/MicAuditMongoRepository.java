package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.MicAuditDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MicAuditMongoRepository {

    private final MongoTemplate mongoTemplate;

    public void save(MicAuditDocument document) {
        mongoTemplate.save(document);
    }
}
