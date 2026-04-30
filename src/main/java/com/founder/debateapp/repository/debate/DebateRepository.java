package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.Debate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DebateRepository extends JpaRepository<Debate, Integer> {
    Optional<Debate> findByIdAndDeletedFalse(Integer id);
    boolean existsByIdAndCreatorIdAndDeletedFalse(Integer id, Integer creatorId);
}
