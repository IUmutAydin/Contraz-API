package com.founder.userservice.repository.user;

import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {
    @Query("SELECT u FROM User u WHERE LOWER(u.email) = LOWER(:email)")
    Optional<User> findByEmail(@Param("email") String email);
    Optional<User> findByIdAndAccountStatusAndEnabledTrue(Integer id, AccountStatus accountStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id AND u.accountStatus = :accountStatus AND u.enabled = true")
    Optional<User> findByIdAndAccountStatusAndEnabledTrueForUpdate(@Param("id") Integer id,
                                                                    @Param("accountStatus") AccountStatus accountStatus);

    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u WHERE LOWER(u.email) = LOWER(:email)")
    boolean existsByEmail(@Param("email") String email);
    boolean existsByUserName(String userName);

    @EntityGraph(attributePaths = "profile")
    @Query("""
            SELECT u FROM User u
            WHERE u.accountStatus = :activeStatus
              AND u.enabled = true
              AND (
                    u.accountLocked = false
                 OR (u.accountLocked = true
                     AND u.accountLockedUntil IS NOT NULL
                     AND u.accountLockedUntil <= CURRENT_TIMESTAMP)
              )
              AND (
                    LOWER(u.userName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(u.firstName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(u.lastName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(CONCAT(CONCAT(u.firstName, ' '), u.lastName)) LIKE LOWER(CONCAT('%', :query, '%'))
              )
            """)
    Page<User> searchActiveUsers(@Param("query") String query,
                                 @Param("activeStatus") AccountStatus activeStatus,
                                 Pageable pageable);

    @EntityGraph(attributePaths = "profile")
    @Query(value = """
            SELECT u FROM User u
            WHERE u.accountStatus = :activeStatus
              AND u.enabled = true
              AND (
                    u.accountLocked = false
                 OR (u.accountLocked = true
                     AND u.accountLockedUntil IS NOT NULL
                     AND u.accountLockedUntil <= CURRENT_TIMESTAMP)
              )
              AND NOT EXISTS (
                    SELECT membership.id FROM ClubMembership membership
                    WHERE membership.club.id = :clubId
                      AND membership.user.id = u.id
                      AND membership.status <> :leftStatus
              )
              AND NOT EXISTS (
                    SELECT relation.id FROM BlockRelation relation
                    WHERE relation.deleted = false
                      AND (
                            (relation.blockerUser.id IN (:requesterId, :creatorId)
                             AND relation.blockedUser.id = u.id)
                         OR (relation.blockedUser.id IN (:requesterId, :creatorId)
                             AND relation.blockerUser.id = u.id)
                      )
              )
              AND (
                    LOWER(u.userName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(u.firstName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(u.lastName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(CONCAT(CONCAT(u.firstName, ' '), u.lastName)) LIKE LOWER(CONCAT('%', :query, '%'))
              )
            """,
            countQuery = """
            SELECT COUNT(u) FROM User u
            WHERE u.accountStatus = :activeStatus
              AND u.enabled = true
              AND (
                    u.accountLocked = false
                 OR (u.accountLocked = true
                     AND u.accountLockedUntil IS NOT NULL
                     AND u.accountLockedUntil <= CURRENT_TIMESTAMP)
              )
              AND NOT EXISTS (
                    SELECT membership.id FROM ClubMembership membership
                    WHERE membership.club.id = :clubId
                      AND membership.user.id = u.id
                      AND membership.status <> :leftStatus
              )
              AND NOT EXISTS (
                    SELECT relation.id FROM BlockRelation relation
                    WHERE relation.deleted = false
                      AND (
                            (relation.blockerUser.id IN (:requesterId, :creatorId)
                             AND relation.blockedUser.id = u.id)
                         OR (relation.blockedUser.id IN (:requesterId, :creatorId)
                             AND relation.blockerUser.id = u.id)
                      )
              )
              AND (
                    LOWER(u.userName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(u.firstName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(u.lastName) LIKE LOWER(CONCAT('%', :query, '%'))
                 OR LOWER(CONCAT(CONCAT(u.firstName, ' '), u.lastName)) LIKE LOWER(CONCAT('%', :query, '%'))
              )
            """)
    Page<User> searchActiveUsersForClubInvite(@Param("clubId") Integer clubId,
                                              @Param("requesterId") Integer requesterId,
                                              @Param("creatorId") Integer creatorId,
                                              @Param("query") String query,
                                              @Param("activeStatus") AccountStatus activeStatus,
                                              @Param("leftStatus") ClubMembershipStatus leftStatus,
                                              Pageable pageable);
}
