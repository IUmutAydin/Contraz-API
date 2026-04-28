package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.DebateParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DebateParticipantRepository extends JpaRepository<DebateParticipant, Integer> {
}
