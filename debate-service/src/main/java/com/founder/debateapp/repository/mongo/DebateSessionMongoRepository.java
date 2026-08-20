package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.util.PageUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class DebateSessionMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateSessionDocument save(DebateSessionDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<DebateSessionDocument> findByDebateId(Integer debateId) {
        var query = new Query(Criteria.where("debateId").is(debateId)
                .and("deleted").ne(true));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateSessionDocument.class));
    }

    public Optional<DebateSessionDocument> findByDebateIdIncludingDeleted(Integer debateId) {
        var query = new Query(Criteria.where("debateId").is(debateId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateSessionDocument.class));
    }

    public Page<DebateSessionDocument> search(Integer creatorId, DebateStatus status, DebateVisibility visibility, DebateFormat format,
                                                 List<String> tags, String search,
                                                 boolean excludeDeleted, Pageable pageable) {
        return search(creatorId, status, visibility, format, tags, search, excludeDeleted, Set.of(), pageable);
    }

    public Page<DebateSessionDocument> search(Integer creatorId, DebateStatus status, DebateVisibility visibility, DebateFormat format,
                                                 List<String> tags, String search,
                                                 boolean excludeDeleted, Set<Integer> blockedCreatorIds, Pageable pageable) {
        Criteria criteria = new Criteria();
        if (creatorId != null) criteria.and("creator.userId").is(creatorId);
        if (blockedCreatorIds != null && !blockedCreatorIds.isEmpty()) {
            criteria.and("creator.userId").nin(blockedCreatorIds);
        }
        if (status != null) criteria.and("status").is(status.name());
        if (visibility != null) criteria.and("visibility").is(visibility.name());
        if (format != null) criteria.and("format").is(format.name());
        if (tags != null && !tags.isEmpty()) criteria.and("tags").all(tags);
        if (excludeDeleted) criteria.and("deleted").ne(true);

        Query query;
        if (search != null && !search.isBlank()) {
            query = new Query(criteria.orOperator(
                    Criteria.where("title").regex(search, "i"),
                    Criteria.where("description").regex(search, "i")
            ));
        } else {
            query = new Query(criteria);
        }

        return PageUtils.queryPage(mongoTemplate, query, DebateSessionDocument.class, pageable);
    }

    public Page<DebateSessionDocument> findByIds(List<Integer> debateIds, boolean excludeDeleted, Pageable pageable) {
        return findByIds(debateIds, excludeDeleted, Set.of(), pageable);
    }

    public Page<DebateSessionDocument> findByIds(List<Integer> debateIds, boolean excludeDeleted,
                                                  Set<Integer> blockedCreatorIds, Pageable pageable) {
        if (debateIds == null || debateIds.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        Criteria criteria = new Criteria();
        criteria.and("debateId").in(debateIds);
        if (blockedCreatorIds != null && !blockedCreatorIds.isEmpty()) {
            criteria.and("creator.userId").nin(blockedCreatorIds);
        }
        if (excludeDeleted) criteria.and("deleted").ne(true);
        Query query = new Query(criteria);
        return PageUtils.queryPage(mongoTemplate, query, DebateSessionDocument.class, pageable);
    }
}
