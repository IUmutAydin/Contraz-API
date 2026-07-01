package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.MicAuditDocument;
import com.founder.debateapp.repository.mongo.MicAuditMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MicAuditDocumentService {

    private final MicAuditMongoRepository repository;

    public void saveAudit(Integer debateId, Integer userId, String action,
                          Integer byUserId, String side) {
        var doc = MicAuditDocument.builder()
                .debateId(debateId)
                .userId(userId)
                .action(action)
                .byUserId(byUserId)
                .side(side)
                .build();
        repository.save(doc);
    }
}
