package com.founder.debateapp.repository.debate;

import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DebateParticipantRepository extends JpaRepository<DebateParticipant, Integer> {
    Optional<DebateParticipant> findByDebateIdAndUserId(Integer debateId, Integer userId);

    @Query("SELECT p FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.userId = :userId AND p.role IN :roles")
    Optional<DebateParticipant> findByDebateIdAndUserIdAndRoleIn(
            @Param("debateId") Integer debateId,
            @Param("userId") Integer userId,
            @Param("roles") List<ParticipantRole> roles);

    @Query("SELECT COUNT(p) FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status = 'ACCEPTED' AND p.side <> :excludeSide")
    long countAcceptedByDebateIdAndSideNot(
            @Param("debateId") Integer debateId,
            @Param("excludeSide") ParticipantSide excludeSide);

    @Query("SELECT p.userId FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status = 'ACCEPTED'")
    List<Integer> findAcceptedUserIdsByDebateId(@Param("debateId") Integer debateId);

    @Query("SELECT p.userId FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status = 'ACCEPTED' AND p.role IN :roles")
    List<Integer> findUserIdsByDebateIdAndRoleIn(
            @Param("debateId") Integer debateId,
            @Param("roles") List<ParticipantRole> roles);
}
