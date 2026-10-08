package com.founder.debateservice.repository.debate;

import com.founder.debateservice.entity.debate.MvpVote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MvpVoteRepository extends JpaRepository<MvpVote, Integer> {
    Optional<MvpVote> findByDebateIdAndVoterId(Integer debateId, Integer voterId);
    boolean existsByDebateId(Integer debateId);
}
