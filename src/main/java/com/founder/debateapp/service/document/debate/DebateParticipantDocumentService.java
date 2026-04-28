package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.repository.MongoDebateParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DebateParticipantDocumentService {

    private final MongoDebateParticipantRepository repository;

    public DebateParticipantDocument findByDebateId(Integer debateId) {
        return repository.findBySessionDebateId(debateId);
    }

    public void save(DebateParticipantDocument document) {
        repository.save(document);
    }
}
