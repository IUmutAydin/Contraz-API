package com.founder.debateservice.repository.club;

import com.founder.debateservice.entity.club.ClubMembership;
import com.founder.debateservice.entity.club.ClubMembershipRole;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubMembershipRepository extends JpaRepository<ClubMembership, Integer> {

    Optional<ClubMembership> findByClubIdAndUserId(Integer clubId, Integer userId);

    boolean existsByClubIdAndUserIdAndStatus(Integer clubId, Integer userId, ClubMembershipStatus status);

    @Query("select membership.userId from ClubMembership membership where membership.clubId = :clubId and membership.status = :status")
    List<Integer> findUserIdsByClubIdAndStatus(@Param("clubId") Integer clubId,
                                               @Param("status") ClubMembershipStatus status);

    @Query("select membership.userId from ClubMembership membership where membership.clubId = :clubId and membership.status = :status and membership.role in :roles")
    List<Integer> findUserIdsByClubIdAndStatusAndRoleIn(@Param("clubId") Integer clubId,
                                                        @Param("status") ClubMembershipStatus status,
                                                        @Param("roles") Collection<ClubMembershipRole> roles);
}
