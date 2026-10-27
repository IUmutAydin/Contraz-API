package com.founder.debateservice.repository.debate;

import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.Vote;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VoteRepository extends JpaRepository<Vote, Integer> {
    Optional<Vote> findByDebateIdAndVoterId(Integer debateId, Integer voterId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select vote from Vote vote where vote.debate.id = :debateId and vote.voterId = :voterId")
    Optional<Vote> findByDebateIdAndVoterIdForUpdate(@Param("debateId") Integer debateId,
                                                      @Param("voterId") Integer voterId);

    @Query("select count(vote) from Vote vote where vote.debate.id = :debateId and vote.side = :side")
    long countByDebateIdAndSide(@Param("debateId") Integer debateId,
                                @Param("side") ParticipantSide side);
    boolean existsByDebateId(Integer debateId);
}
