package com.founder.debateapp.repository.redis;

import com.founder.debateapp.document.redis.LiveParticipantDocument;
import com.redis.om.spring.repository.RedisDocumentRepository;

public interface LiveParticipantRedisRepository extends RedisDocumentRepository<LiveParticipantDocument, String> {
}
