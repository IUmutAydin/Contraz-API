package com.founder.userservice.repository.club;

import com.founder.userservice.entity.club.Club;
import com.founder.userservice.entity.club.ClubMembership;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.entity.user.AccountStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Tuple;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubMembershipRepository extends JpaRepository<ClubMembership, Integer> {

    Optional<ClubMembership> findByClubIdAndUserId(Integer clubId, Integer userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select membership from ClubMembership membership where membership.club.id = :clubId and membership.user.id = :userId")
    Optional<ClubMembership> findByClubIdAndUserIdForUpdate(@Param("clubId") Integer clubId,
                                                            @Param("userId") Integer userId);

    Optional<ClubMembership> findByClubIdAndUserIdAndDeletedFalse(Integer clubId, Integer userId);

    @Query("""
            select membership
            from ClubMembership membership
            join membership.user user
            where membership.club.id = :clubId
              and membership.status in :statuses
              and membership.role in :roles
              and membership.deleted = false
              and user.accountStatus = :activeStatus
            """)
    Page<ClubMembership> findAllByClubIdAndStatusInAndRoleIn(@Param("clubId") Integer clubId,
                                                     @Param("statuses") Collection<ClubMembershipStatus> statuses,
                                                     @Param("roles") Collection<ClubMembershipRole> roles,
                                                     @Param("activeStatus") AccountStatus activeStatus,
                                                     Pageable pageable);

    @Query("""
            select membership.club
            from ClubMembership membership
            where membership.user.id = :userId
              and membership.user.accountStatus = :activeStatus
              and membership.status = :status
              and membership.role in :roles
              and membership.deleted = false
              and membership.club.deleted = false
            """)
    Page<Club> findParticipatedClubs(@Param("userId") Integer userId,
                                     @Param("status") ClubMembershipStatus status,
                                     @Param("roles") Collection<ClubMembershipRole> roles,
                                     @Param("activeStatus") AccountStatus activeStatus,
                                     Pageable pageable);

    @Query("""
            select membership.club.id as clubId, count(membership) as memberCount
            from ClubMembership membership
            where membership.club.id in :clubIds
              and membership.status = :status
            group by membership.club.id
            """)
    List<Tuple> countMembersByClubIdsAndStatus(@Param("clubIds") Collection<Integer> clubIds,
                                               @Param("status") ClubMembershipStatus status);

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
