package com.founder.debateservice.repository.redis;

import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.redis.om.spring.search.stream.EntityStream;
import com.redis.om.spring.search.stream.SearchStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

import static com.founder.debateservice.document.redis.LiveParticipantDocument$.*;

@Repository
@RequiredArgsConstructor
public class LiveParticipantQueryRepository {

    private final EntityStream entityStream;

    public List<LiveParticipantDocument> findByFilters(Integer debateId, ParticipantStatus status,
                                                         List<ParticipantRole> roles, ParticipantSide side) {
        try (SearchStream<LiveParticipantDocument> stream = entityStream.of(LiveParticipantDocument.class)) {
            SearchStream<LiveParticipantDocument> filtered = stream.filter(DEBATE_ID.eq(debateId));

            if (status != null) filtered = filtered.filter(STATUS.eq(status.name()));
            if (roles != null && !roles.isEmpty()) {
                filtered = filtered.filter(ROLE.in(roles.stream().map(Enum::name).toList()));
            }
            if (side != null) filtered = filtered.filter(SIDE.eq(side.name()));

            return filtered.collect(Collectors.toList());
        }
    }
}
