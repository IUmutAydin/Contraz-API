package com.founder.fileservice.repository.club;

import com.founder.fileservice.entity.club.ClubMembershipAccess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClubMembershipAccessRepository extends JpaRepository<ClubMembershipAccess, Integer> {

    Optional<ClubMembershipAccess> findByClubIdAndUserId(Integer clubId, Integer userId);

    Optional<ClubMembershipAccess> findByClubIdAndStatusAndRoleAndDeletedFalse(
            Integer clubId, String status, String role);

    boolean existsByClubIdAndUserIdAndStatusAndRoleIn(Integer clubId, Integer userId, String status,
                                                       java.util.Collection<String> roles);

    @Modifying
    @Query("DELETE FROM ClubMembershipAccess access WHERE access.clubId = :clubId")
    void deleteAllByClubId(@Param("clubId") Integer clubId);

    @Modifying
    @Query("DELETE FROM ClubMembershipAccess access WHERE access.userId = :userId")
    int deleteAllByUserId(@Param("userId") Integer userId);
}
