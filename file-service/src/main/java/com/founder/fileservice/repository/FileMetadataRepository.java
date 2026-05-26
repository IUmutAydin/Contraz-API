package com.founder.fileservice.repository;

import com.founder.fileservice.entity.FileMetadata;
import com.founder.fileservice.entity.FileStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface FileMetadataRepository extends JpaRepository<FileMetadata, Integer> {
    
    List<FileMetadata> findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(Integer debateId, FileStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FileMetadata f WHERE f.id = :id AND f.deleted = false")
    Optional<FileMetadata> findByIdAndDeletedFalseForUpdate(@Param("id") Integer id);
}
