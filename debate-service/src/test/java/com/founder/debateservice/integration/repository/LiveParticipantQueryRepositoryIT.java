package com.founder.debateservice.integration.repository;

import com.founder.debateservice.config.BaseIT;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.repository.redis.LiveParticipantQueryRepository;
import com.founder.debateservice.repository.redis.LiveParticipantRedisRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LiveParticipantQueryRepositoryIT extends BaseIT {

    @Autowired
    private LiveParticipantQueryRepository queryRepository;

    @Autowired
    private LiveParticipantRedisRepository participantRepository;

    @Test
    void findByFilters_multipleRoles_returnsMatchesForEitherRole() {
        Integer debateId = 98123;
        var creator = participant(debateId, 11, "CREATOR");
        var moderator = participant(debateId, 12, "MODERATOR");
        var member = participant(debateId, 13, "PARTICIPANT");
        participantRepository.saveAll(List.of(creator, moderator, member));

        try {
            var result = queryRepository.findByFilters(debateId, ParticipantStatus.ACCEPTED,
                    List.of(ParticipantRole.CREATOR, ParticipantRole.MODERATOR), ParticipantSide.FOR);

            assertThat(result).extracting(LiveParticipantDocument::getUserId)
                    .containsExactlyInAnyOrder(11, 12);
        } finally {
            participantRepository.deleteAllById(List.of(creator.getId(), moderator.getId(), member.getId()));
        }
    }

    private LiveParticipantDocument participant(Integer debateId, Integer userId, String role) {
        return LiveParticipantDocument.builder()
                .id(debateId + ":" + userId)
                .debateId(debateId)
                .userId(userId)
                .side("FOR")
                .role(role)
                .status("ACCEPTED")
                .build();
    }
}
