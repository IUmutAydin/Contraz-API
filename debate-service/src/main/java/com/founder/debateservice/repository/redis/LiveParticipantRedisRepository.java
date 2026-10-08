package com.founder.debateservice.repository.redis;

import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

public interface LiveParticipantRedisRepository extends RedisDocumentRepository<LiveParticipantDocument, String> {
}