package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.Debate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DebateRepository extends JpaRepository<Debate, Integer> {
}
