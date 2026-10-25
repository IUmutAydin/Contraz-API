package com.founder.debateservice.service.document;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateSessionMongoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionService {

    private final DebateSessionMongoRepository repository;
    private final DocumentMapper documentMapper;

    public DebateSessionDocument findByDebateIdOrThrow(Integer debateId) {
        return repository.findByDebateId(debateId)
                .orElseThrow(() -> new DebateException(BusinessErrorCodes.DEBATE_NOT_FOUND));
    }

    public void updateFromEvent(DebateUpdatedEvent event) {
        var document = repository.findByDebateIdIncludingDeleted(event.debateId()).orElse(null);
        if (document == null) {
            log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
            return;
        }
        documentMapper.updateFromEvent(event, document);
        if (event.tags() != null) document.setTags(event.tags());
        document.setDeleted(event.deleted());
        if (event.clubId() == null) {
            document.setClub(null);
        } else if (document.getClub() == null) {
            document.setClub(documentMapper.toClubEmbed(event));
        } else {
            documentMapper.updateClubFromEvent(event, document.getClub());
        }
        repository.save(document);
    }

    public void updateClubSnapshot(Integer clubId, String title, String bannerRef) {
        var updatedCount = repository.updateClubSnapshot(clubId, title, bannerRef);
        log.debug("Updated club snapshot in debate documents for clubId={}, updatedCount={}",
                clubId, updatedCount);
    }

    public Page<DebateSessionDocument> search(Integer creatorId, Integer clubId, DebateStatus status,
                                                 DebateVisibility visibility, DebateFormat format, List<String> tags,
                                                 String search, boolean excludeDeleted,
                                                 Set<Integer> blockedCreatorIds, Pageable pageable) {
        return repository.search(creatorId, clubId, status, visibility, format, tags, search,
                excludeDeleted, blockedCreatorIds, pageable);
    }

    public Page<DebateSessionDocument> findByIds(List<Integer> debateIds, boolean excludeDeleted,
                                                  Set<Integer> blockedCreatorIds, Pageable pageable) {
        return repository.findByIds(debateIds, excludeDeleted, blockedCreatorIds, pageable);
    }
}
