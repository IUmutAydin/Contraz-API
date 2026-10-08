package com.founder.debateservice.repository.debate;

import com.founder.debateservice.entity.debate.DebateOutcome;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DebateOutcomeRepository extends JpaRepository<DebateOutcome, Integer> {
    Optional<DebateOutcome> findByDebateId(Integer debateId);
}
