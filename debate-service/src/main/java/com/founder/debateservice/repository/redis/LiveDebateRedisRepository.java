package com.founder.debateservice.repository.redis;

import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

public interface LiveDebateRedisRepository extends RedisDocumentRepository<LiveDebateDocument, Integer> {
}
