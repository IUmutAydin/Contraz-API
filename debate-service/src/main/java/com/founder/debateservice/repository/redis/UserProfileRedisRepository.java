package com.founder.debateservice.repository.redis;

import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

public interface UserProfileRedisRepository extends RedisDocumentRepository<CachedUserProfileDocument, Integer> {
}
