package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DebateParticipantRepository extends JpaRepository<DebateParticipant, Integer> {
    List<DebateParticipant> findByDebateId(Integer debateId);
    Optional<DebateParticipant> findByDebateIdAndUserId(Integer debateId, Integer userId);
    boolean existsByDebateIdAndUserIdAndStatusIn(Integer debateId, Integer userId, List<ParticipantStatus> statuses);
    long countByDebateIdAndStatusIn(Integer debateId, List<ParticipantStatus> statuses);
}
