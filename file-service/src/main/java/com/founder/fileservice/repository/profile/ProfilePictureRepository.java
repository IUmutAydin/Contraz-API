package com.founder.fileservice.repository.profile;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProfilePictureRepository extends JpaRepository<ProfilePictureMetadata, Integer> {
    @Query("SELECT p FROM ProfilePictureMetadata p WHERE p.id = :id AND p.deleted = false")
    Optional<ProfilePictureMetadata> findByIdAndDeletedFalse(@Param("id") Integer id);

    @Query("SELECT p FROM ProfilePictureMetadata p WHERE p.status = :status AND p.deleted = false AND p.expiresAt < :cutoff")
    List<ProfilePictureMetadata> findExpiredByStatus(@Param("status") FileStatus status, @Param("cutoff") Instant cutoff, Pageable pageable);

    @Query("SELECT p FROM ProfilePictureMetadata p WHERE p.status = 'FAILED' AND p.deleted = false")
    List<ProfilePictureMetadata> findAllFailed(Pageable pageable);

    @Query("SELECT p FROM ProfilePictureMetadata p WHERE p.userId = :userId AND p.deleted = false")
    List<ProfilePictureMetadata> findAllByUserIdAndDeletedFalse(@Param("userId") Integer userId);

    Optional<ProfilePictureMetadata> findFirstByUserIdAndDeletedFalseOrderByCreatedAtDesc(Integer userId);

    Optional<ProfilePictureMetadata> findFirstByUserIdOrderByCreatedAtDesc(Integer userId);

    @Modifying
    @Query("UPDATE ProfilePictureMetadata p SET p.status = 'COMPLETED', p.updatedAt = :updatedAt "
            + "WHERE p.id = :id AND p.status = 'PENDING' AND p.deleted = false")
    int updateStatusToCompletedIfPending(@Param("id") Integer id, @Param("updatedAt") Instant updatedAt);

    @Modifying
    @Query("UPDATE ProfilePictureMetadata p SET p.status = 'FAILED' "
            + "WHERE p.id = :id AND p.status = 'PENDING' AND p.deleted = false")
    int markAsFailed(@Param("id") Integer id);
}
