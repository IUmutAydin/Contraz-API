package com.founder.debateapp.repository.redis;

import com.founder.debateapp.document.redis.CachedPresenceDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

public interface PresenceRedisRepository extends RedisDocumentRepository<CachedPresenceDocument, Integer> {
}
