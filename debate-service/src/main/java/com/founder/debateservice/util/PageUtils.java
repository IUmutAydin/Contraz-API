package com.founder.debateservice.util;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

public final class PageUtils {

    private PageUtils() {}

    public static <T> Page<T> slice(List<T> items, Pageable pageable) {
        int total = items.size();
        int start = (int) pageable.getOffset();
        if (start >= total) return new PageImpl<>(List.of(), pageable, total);
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(items.subList(start, end), pageable, total);
    }

    public static <T> Page<T> queryPage(MongoTemplate mongoTemplate, Query query,
                                         Class<T> clazz, Pageable pageable) {
        long total = mongoTemplate.count(query, clazz);
        var content = mongoTemplate.find(query.with(pageable), clazz);
        return new PageImpl<>(content, pageable, total);
    }
}
