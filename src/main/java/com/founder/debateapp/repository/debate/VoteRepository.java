package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.Vote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VoteRepository extends JpaRepository<Vote, Integer> {
    Optional<Vote> findByDebateIdAndVoterId(Integer debateId, Integer voterId);
    long countByDebateIdAndSide(Integer debateId, ParticipantSide side);
    long countByDebateId(Integer debateId);
}
