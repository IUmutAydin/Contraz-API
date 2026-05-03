package com.founder.debateapp.repository.mongo;

import com.founder.debateapp.document.debate.DebateSessionDocument;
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

@Repository
@RequiredArgsConstructor
public class DebateSessionMongoRepository {

    private final MongoTemplate mongoTemplate;

    public DebateSessionDocument save(DebateSessionDocument document) {
        return mongoTemplate.save(document);
    }

    public Optional<DebateSessionDocument> findByDebateId(Integer debateId) {
        var query = new Query(Criteria.where("debateId").is(debateId));
        return Optional.ofNullable(mongoTemplate.findOne(query, DebateSessionDocument.class));
    }

    public Page<DebateSessionDocument> search(String status, String visibility, String format,
                                                List<String> tags, String search,
                                                boolean excludeDeleted, Pageable pageable) {
        var criteria = new Criteria();

        if (status != null) {
            criteria.and("status").is(status);
        }
        if (visibility != null) {
            criteria.and("visibility").is(visibility);
        }
        if (format != null) {
            criteria.and("format").is(format);
        }
        if (tags != null && !tags.isEmpty()) {
            criteria.and("tags").all(tags);
        }
        if (search != null && !search.isBlank()) {
            criteria.orOperator(
                    Criteria.where("title").regex(search, "i"),
                    Criteria.where("topic").regex(search, "i")
            );
        }
        if (excludeDeleted) {
            criteria.and("deleted").ne(true);
        }

        var query = new Query(criteria).with(pageable);
        var total = mongoTemplate.count(query, DebateSessionDocument.class);
        var content = mongoTemplate.find(query, DebateSessionDocument.class);
        return new PageImpl<>(content, pageable, total);
    }

    public List<DebateSessionDocument> findByStatus(String status) {
        return mongoTemplate.find(
                new Query(Criteria.where("status").is(status)),
                DebateSessionDocument.class
        );
    }
}
