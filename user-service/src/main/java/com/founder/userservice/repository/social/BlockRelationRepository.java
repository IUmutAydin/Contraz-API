package com.founder.userservice.repository.social;

import com.founder.userservice.entity.social.BlockRelation;
import com.founder.userservice.entity.user.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface BlockRelationRepository extends JpaRepository<BlockRelation, Integer> {

    @Query("select relation from BlockRelation relation where relation.blockerUser.id = :blockerUserId and relation.blockedUser.id = :blockedUserId and relation.deleted = false")
    Optional<BlockRelation> findActiveRelation(@Param("blockerUserId") Integer blockerUserId,
                                                @Param("blockedUserId") Integer blockedUserId);

    @Query("select count(relation) > 0 from BlockRelation relation where relation.blockerUser.id = :blockerUserId and relation.blockedUser.id = :blockedUserId and relation.deleted = false")
    boolean existsActiveRelation(@Param("blockerUserId") Integer blockerUserId,
                                 @Param("blockedUserId") Integer blockedUserId);

    @Query("""
            select relation.blockedUser from BlockRelation relation
            where relation.blockerUser.id = :blockerUserId
              and relation.deleted = false
              and relation.blockedUser.deleted = false
              and relation.blockedUser.enabled = true
              and relation.blockedUser.accountLocked = false
            order by relation.blockedUser.userName
            """)
    @EntityGraph(attributePaths = "blockedUser.profile")
    Page<User> findBlockedUsers(@Param("blockerUserId") Integer blockerUserId,
                                Pageable pageable);

    @Modifying
    @Query("delete from BlockRelation relation where relation.blockerUser.id = :userId or relation.blockedUser.id = :userId")
    void deleteAllByUserId(@Param("userId") Integer userId);
}
