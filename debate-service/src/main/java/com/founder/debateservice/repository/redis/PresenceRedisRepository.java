package com.founder.debateservice.repository.redis;

import com.founder.debateservice.document.redis.CachedPresenceDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

import java.util.List;

public interface PresenceRedisRepository extends RedisDocumentRepository<CachedPresenceDocument, Integer> {

    List<CachedPresenceDocument> findByStatus(String status);
}
