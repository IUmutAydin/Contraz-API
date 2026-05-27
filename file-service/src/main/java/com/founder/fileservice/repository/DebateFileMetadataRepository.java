package com.founder.fileservice.repository;

import com.founder.fileservice.entity.DebateFileMetadata;
import com.founder.fileservice.entity.FileStatus;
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
public interface DebateFileMetadataRepository extends JpaRepository<DebateFileMetadata, Integer> {

    List<DebateFileMetadata> findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(Integer debateId, FileStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM DebateFileMetadata f WHERE f.id = :id AND f.deleted = false")
    Optional<DebateFileMetadata> findByIdAndDeletedFalseForUpdate(@Param("id") Integer id);

    @Query("SELECT f FROM DebateFileMetadata f WHERE f.status = :status AND f.deleted = false AND f.expiresAt < :cutoff")
    List<DebateFileMetadata> findExpiredByStatus(@Param("status") FileStatus status, @Param("cutoff") Instant cutoff, Pageable pageable);

    @Query("SELECT f FROM DebateFileMetadata f WHERE f.status = 'FAILED' AND f.deleted = false")
    List<DebateFileMetadata> findAllFailed(Pageable pageable);
}
