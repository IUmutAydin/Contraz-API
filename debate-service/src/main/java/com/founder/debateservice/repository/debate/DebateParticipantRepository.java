package com.founder.debateservice.repository.debate;

import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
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
public interface DebateParticipantRepository extends JpaRepository<DebateParticipant, Integer> {
    Optional<DebateParticipant> findByDebateIdAndUserId(Integer debateId, Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select participant from DebateParticipant participant where participant.debate.id = :debateId and participant.userId = :userId")
    Optional<DebateParticipant> findByDebateIdAndUserIdForUpdate(@Param("debateId") Integer debateId,
                                                                  @Param("userId") Integer userId);

    @Query("SELECT p FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.userId = :userId AND p.role IN :roles")
    Optional<DebateParticipant> findByDebateIdAndUserIdAndRoleIn(
            @Param("debateId") Integer debateId,
            @Param("userId") Integer userId,
            @Param("roles") List<ParticipantRole> roles);

    @Query("SELECT COUNT(p) FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status = 'ACCEPTED' AND p.side <> :excludeSide")
    long countAcceptedByDebateIdAndSideNot(
            @Param("debateId") Integer debateId,
            @Param("excludeSide") ParticipantSide excludeSide);

    @Query("SELECT COUNT(p) FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status = :status")
    long countByDebateIdAndStatus(
            @Param("debateId") Integer debateId,
            @Param("status") ParticipantStatus status);

    @Query("SELECT p.userId FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status = 'ACCEPTED'")
    List<Integer> findAcceptedUserIdsByDebateId(@Param("debateId") Integer debateId);

    @Query("SELECT p.userId FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status <> :excludedStatus")
    List<Integer> findUserIdsByDebateIdAndStatusNot(@Param("debateId") Integer debateId,
                                                    @Param("excludedStatus") ParticipantStatus excludedStatus);

    @Query("SELECT p.userId FROM DebateParticipant p WHERE p.debate.id = :debateId AND p.status = 'ACCEPTED' AND p.role IN :roles")
    List<Integer> findUserIdsByDebateIdAndRoleIn(
            @Param("debateId") Integer debateId,
            @Param("roles") List<ParticipantRole> roles);
}
