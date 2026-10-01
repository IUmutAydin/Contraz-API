package com.founder.userservice.repository.social;

import com.founder.userservice.entity.social.FollowRelation;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface FollowRelationRepository extends JpaRepository<FollowRelation, Integer> {

    @Query("select relation from FollowRelation relation where relation.followerUser.id = :followerUserId and relation.followedUser.id = :followedUserId and relation.deleted = false")
    Optional<FollowRelation> findActiveRelation(@Param("followerUserId") Integer followerUserId,
                                                 @Param("followedUserId") Integer followedUserId);

    @Query("select count(relation) > 0 from FollowRelation relation where relation.followerUser.id = :followerUserId and relation.followedUser.id = :followedUserId and relation.deleted = false")
    boolean existsActiveRelation(@Param("followerUserId") Integer followerUserId,
                                 @Param("followedUserId") Integer followedUserId);

    @Query("""
            select relation.followedUser from FollowRelation relation
            where relation.followerUser.id = :followerUserId
              and relation.deleted = false
              and relation.followedUser.accountStatus = :activeStatus
              and relation.followedUser.enabled = true
              and relation.followedUser.accountLocked = false
            order by relation.followedUser.userName
            """)
    @EntityGraph(attributePaths = "followedUser.profile")
    Page<User> findFollowingUsers(@Param("followerUserId") Integer followerUserId,
                                  @Param("activeStatus") AccountStatus activeStatus,
                                  Pageable pageable);

    @Query("""
            select relation.followerUser from FollowRelation relation
            where relation.followedUser.id = :followedUserId
              and relation.deleted = false
              and relation.followerUser.accountStatus = :activeStatus
              and relation.followerUser.enabled = true
              and relation.followerUser.accountLocked = false
            order by relation.followerUser.userName
            """)
    @EntityGraph(attributePaths = "followerUser.profile")
    Page<User> findFollowerUsers(@Param("followedUserId") Integer followedUserId,
                                 @Param("activeStatus") AccountStatus activeStatus,
                                 Pageable pageable);
}
