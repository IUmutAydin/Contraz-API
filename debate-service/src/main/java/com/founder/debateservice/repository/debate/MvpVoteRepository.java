package com.founder.debateservice.repository.debate;

import com.founder.debateservice.entity.debate.MvpVote;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MvpVoteRepository extends JpaRepository<MvpVote, Integer> {
    Optional<MvpVote> findByDebateIdAndVoterId(Integer debateId, Integer voterId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select vote from MvpVote vote where vote.debate.id = :debateId and vote.voterId = :voterId")
    Optional<MvpVote> findByDebateIdAndVoterIdForUpdate(@Param("debateId") Integer debateId,
                                                         @Param("voterId") Integer voterId);

    @Query("select m.candidateId as candidateId, count(m) as voteCount from MvpVote m where m.debate.id = :debateId group by m.candidateId")
    List<CandidateVoteCount> countByDebateIdGroupByCandidate(@Param("debateId") Integer debateId);

    boolean existsByDebateId(Integer debateId);

    interface CandidateVoteCount {

        Integer getCandidateId();

        long getVoteCount();
    }
}
