package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final DebateSessionMongoRepository repository;

    public DebateSessionDocument save(DebateSessionDocument document) {
        return repository.save(document);
    }

    public Optional<DebateSessionDocument> findByDebateId(Integer debateId) {
        return repository.findByDebateId(debateId);
    }

    public DebateSessionDocument findByDebateIdOrThrow(Integer debateId) {
        return repository.findByDebateId(debateId)
                .orElseThrow(DebateNotFoundException::new);
    }

    public Page<DebateSessionDocument> search(String status, String visibility, String format,
                                                List<String> tags, String search,
                                                boolean excludeDeleted, Pageable pageable) {
        return repository.search(status, visibility, format, tags, search, excludeDeleted, pageable);
    }

    public List<DebateSessionDocument> findLiveDebates() {
        return repository.findByStatus("LIVE");
    }
}
