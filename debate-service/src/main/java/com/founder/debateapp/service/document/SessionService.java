package com.founder.debateapp.service.document;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final DebateSessionMongoRepository repository;

    public Optional<DebateSessionDocument> findByDebateId(Integer debateId) {
        return repository.findByDebateId(debateId);
    }

    public DebateSessionDocument findByDebateIdOrThrow(Integer debateId) {
        return repository.findByDebateId(debateId)
                .orElseThrow(DebateNotFoundException::new);
    }

    public Page<DebateSessionDocument> search(Integer creatorId, DebateStatus status, DebateVisibility visibility, DebateFormat format,
                                                 List<String> tags, String search,
                                                 boolean excludeDeleted, Pageable pageable) {
        return repository.search(creatorId, status, visibility, format, tags, search, excludeDeleted, pageable);
    }

    public Page<DebateSessionDocument> search(Integer creatorId, DebateStatus status, DebateVisibility visibility, DebateFormat format,
                                                 List<String> tags, String search, boolean excludeDeleted,
                                                 Set<Integer> blockedCreatorIds, Pageable pageable) {
        return repository.search(creatorId, status, visibility, format, tags, search,
                excludeDeleted, blockedCreatorIds, pageable);
    }

    public Page<DebateSessionDocument> findByIds(List<Integer> debateIds, boolean excludeDeleted, Pageable pageable) {
        return repository.findByIds(debateIds, excludeDeleted, pageable);
    }

    public Page<DebateSessionDocument> findByIds(List<Integer> debateIds, boolean excludeDeleted,
                                                  Set<Integer> blockedCreatorIds, Pageable pageable) {
        return repository.findByIds(debateIds, excludeDeleted, blockedCreatorIds, pageable);
    }
}
