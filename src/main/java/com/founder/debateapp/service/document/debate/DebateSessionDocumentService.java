package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.repository.MongoDebateSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DebateSessionDocumentService {

    private final MongoDebateSessionRepository repository;

    public DebateSessionDocument findByDebateId(Integer debateId) {
        return repository.findByDebateId(debateId);
    }

    public void save(DebateSessionDocument document) {
        repository.save(document);
    }
}
