package com.founder.debateapp.repository.redis;

import com.founder.debateapp.document.redis.CachedUserProfileDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

public interface UserProfileRedisRepository extends RedisDocumentRepository<CachedUserProfileDocument, Integer> {
}
