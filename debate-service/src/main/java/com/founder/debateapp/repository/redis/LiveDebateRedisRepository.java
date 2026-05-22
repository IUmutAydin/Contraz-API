package com.founder.debateapp.repository.redis;

import com.founder.debateapp.document.redis.LiveDebateDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

public interface LiveDebateRedisRepository extends RedisDocumentRepository<LiveDebateDocument, Integer> {
}
