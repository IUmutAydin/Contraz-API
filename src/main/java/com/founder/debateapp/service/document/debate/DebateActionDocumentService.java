package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateActionDocument;
import com.founder.debateapp.repository.MongoDebateActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DebateActionDocumentService {

    private final MongoDebateActionRepository repository;

    public DebateActionDocument findByDebateId(Integer debateId) {
        return repository.findBySessionDebateId(debateId);
    }

    public void save(DebateActionDocument document) {
        repository.save(document);
    }
}
