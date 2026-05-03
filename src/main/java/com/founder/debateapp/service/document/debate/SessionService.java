package com.founder.debateapp.service.document.debate;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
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
    private final ParticipantDocumentService participantDocumentService;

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

    public DebateSessionDocument findByDebateIdWithReadAccess(Integer debateId, Integer userId) {
        var doc = findByDebateIdOrThrow(debateId);
        checkReadAccess(doc, userId);
        return doc;
    }

    public Page<DebateSessionDocument> search(String status, String visibility, String format,
                                                List<String> tags, String search,
                                                boolean excludeDeleted, Pageable pageable) {
        return repository.search(status, visibility, format, tags, search, excludeDeleted, pageable);
    }

    public List<DebateSessionDocument> findLiveDebates() {
        return repository.findByStatus("LIVE");
    }

    private void checkReadAccess(DebateSessionDocument doc, Integer userId) {
        if ("PUBLIC".equals(doc.getVisibility())) return;
        if ("INVITE_ONLY".equals(doc.getVisibility())) {
            if (!participantDocumentService.isParticipant(doc.getDebateId(), userId)) {
                throw new DebateAccessDeniedException();
            }
        }
    }
}
