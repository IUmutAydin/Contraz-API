package com.founder.fileservice.repository;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProfilePictureRepository extends JpaRepository<ProfilePictureMetadata, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProfilePictureMetadata p WHERE p.id = :id AND p.deleted = false")
    Optional<ProfilePictureMetadata> findByIdAndDeletedFalseForUpdate(@Param("id") Integer id);

    @Query("SELECT p FROM ProfilePictureMetadata p WHERE p.status = :status AND p.deleted = false AND p.expiresAt < :cutoff")
    List<ProfilePictureMetadata> findExpiredByStatus(@Param("status") FileStatus status, @Param("cutoff") Instant cutoff, Pageable pageable);

    @Query("SELECT p FROM ProfilePictureMetadata p WHERE p.status = 'FAILED' AND p.deleted = false")
    List<ProfilePictureMetadata> findAllFailed(Pageable pageable);
}
