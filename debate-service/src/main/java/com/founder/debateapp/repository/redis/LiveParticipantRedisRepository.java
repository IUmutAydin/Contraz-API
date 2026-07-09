package com.founder.debateapp.repository.redis;

import com.founder.debateapp.document.redis.LiveParticipantDocument;
import com.redis.om.spring.annotations.Query;
import com.redis.om.spring.repository.RedisDocumentRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LiveParticipantRedisRepository extends RedisDocumentRepository<LiveParticipantDocument, String> {
    
    @Query("@debateId:[$debateId $debateId] (@role:{CREATOR|MODERATOR})")
    List<LiveParticipantDocument> findCreatorOrModeratorByDebateId(@Param("debateId") Integer debateId);

    @Query("@debateId:[$debateId $debateId] (@side:{FOR|AGAINST}) @status:{ACCEPTED}")
    List<LiveParticipantDocument> findSideParticipantsByDebateId(@Param("debateId") Integer debateId);
}
