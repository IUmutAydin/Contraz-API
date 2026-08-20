package com.founder.debateapp.repository.redis;

import com.founder.debateapp.document.redis.LiveDebateDocument;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.redis.om.spring.search.stream.EntityStream;
import com.redis.om.spring.search.stream.SearchStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.founder.debateapp.document.redis.LiveDebateDocument$.*;

@Repository
@RequiredArgsConstructor
public class LiveDebateQueryRepository {

    private final EntityStream entityStream;

    public List<LiveDebateDocument> findByFilters(DebateFormat format, DebateVisibility visibility,
                                                   List<String> tags, String search) {
        return findByFilters(format, visibility, tags, search, Set.of());
    }

    public List<LiveDebateDocument> findByFilters(DebateFormat format, DebateVisibility visibility,
                                                   List<String> tags, String search,
                                                   Set<Integer> blockedCreatorIds) {
        try (SearchStream<LiveDebateDocument> stream = entityStream.of(LiveDebateDocument.class)) {
            SearchStream<LiveDebateDocument> filtered = stream;

            if (format != null) {
                filtered = filtered.filter(FORMAT.eq(format.name()));
            }
            if (visibility != null) {
                filtered = filtered.filter(VISIBILITY.eq(visibility.name()));
            }
            if (search != null && !search.isBlank()) {
                filtered = filtered.filter(TITLE.containing(search));
            }
            if (tags != null && !tags.isEmpty()) {
                filtered = filtered.filter(TAGS.containsAll(tags));
            }
            if (blockedCreatorIds != null && !blockedCreatorIds.isEmpty()) {
                for (Integer blockedCreatorId : blockedCreatorIds) {
                    filtered = filtered.filter(CREATOR_ID.notEq(blockedCreatorId));
                }
            }

            return filtered.collect(Collectors.toList());
        }
    }

    public List<Integer> findAllIds() {
        try (SearchStream<LiveDebateDocument> stream = entityStream.of(LiveDebateDocument.class)) {
            return stream.collect(Collectors.toList()).stream()
                    .map(LiveDebateDocument::getId)
                    .collect(Collectors.toList());
        }
    }
}
