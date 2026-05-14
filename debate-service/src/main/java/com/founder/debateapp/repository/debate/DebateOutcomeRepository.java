package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.DebateOutcome;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DebateOutcomeRepository extends JpaRepository<DebateOutcome, Integer> {
    Optional<DebateOutcome> findByDebateId(Integer debateId);
}
