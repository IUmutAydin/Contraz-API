package com.founder.userservice.repository.club;

import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubMembershipRepository extends JpaRepository<ClubMembership, Integer> {

    Optional<ClubMembership> findByClubIdAndUserId(Integer clubId, Integer userId);

    @Query("""
            select membership
            from ClubMembership membership
            join membership.user user
            where membership.club.id = :clubId
              and membership.status in :statuses
              and membership.deleted = false
              and user.deleted = false
            """)
    Page<ClubMembership> findAllByClubIdAndStatusIn(@Param("clubId") Integer clubId,
                                                     @Param("statuses") Collection<ClubMembershipStatus> statuses,
                                                     Pageable pageable);

    long countByClubIdAndStatus(Integer clubId, ClubMembershipStatus status);

    boolean existsByClubIdAndUserIdAndStatusAndRoleAndDeletedFalse(Integer clubId,
                                                                    Integer userId,
                                                                    ClubMembershipStatus status,
                                                                    ClubMembershipRole role);

    @Query("select membership.user.id from ClubMembership membership where membership.club.id = :clubId and membership.status = :status and membership.role in :roles")
    List<Integer> findUserIdsByClubIdAndStatusAndRoleIn(@Param("clubId") Integer clubId,
                                                        @Param("status") ClubMembershipStatus status,
                                                        @Param("roles") Collection<ClubMembershipRole> roles);
}
