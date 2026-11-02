package com.founder.debateservice.repository.debate;

import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface DebateRepository extends JpaRepository<Debate, Integer> {
    Optional<Debate> findByIdAndDeletedFalse(Integer id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT d FROM Debate d WHERE d.id = :id AND d.deleted = false")
    Optional<Debate> findByIdAndDeletedFalseForVoteCast(@Param("id") Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Debate d WHERE d.id = :id AND d.deleted = false")
    Optional<Debate> findByIdAndDeletedFalseForUpdate(@Param("id") Integer id);

    @Modifying
    @Query("UPDATE Debate d SET d.status = 'LIVE', d.startedAt = :now WHERE d.id = :id AND d.status IN ('DRAFT','SCHEDULED')")
    int startIfValid(@Param("id") Integer id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE Debate d SET d.status = 'COMPLETED', d.endedAt = :now, " +
            "d.voteStatus = CASE WHEN d.voteStatus = 'OPEN' THEN 'CLOSED' ELSE d.voteStatus END " +
            "WHERE d.id = :id AND d.status = 'LIVE' AND d.voteStatus <> 'OPEN'")
    int endIfValid(@Param("id") Integer id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE Debate d SET d.voteStatus = 'OPEN', d.voteEndsAt = :endsAt WHERE d.id = :id AND d.status = 'LIVE' AND d.voteStatus = 'CLOSED'")
    int openVoteIfValid(@Param("id") Integer id, @Param("endsAt") Instant endsAt);

    @Modifying
    @Query("UPDATE Debate d SET d.voteStatus = 'COMPLETED' WHERE d.id = :id AND d.voteStatus = 'OPEN'")
    int closeVoteIfValid(@Param("id") Integer id);

    @Modifying
    @Query("UPDATE Debate d SET d.status = 'DEPLETED', d.endedAt = :now, " +
            "d.voteStatus = CASE WHEN d.voteStatus = 'OPEN' THEN 'CLOSED' ELSE d.voteStatus END " +
            "WHERE d.id = :id AND d.status = 'LIVE'")
    int depleteIfValid(@Param("id") Integer id, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE Debate d SET d.status = 'CANCELLED', d.updatedAt = :now WHERE d.id = :id AND d.status = :expected")
    int cancelIfValid(@Param("id") Integer id, @Param("expected") DebateStatus expected, @Param("now") Instant now);
}

