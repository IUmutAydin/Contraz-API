package com.founder.fileservice.repository.club;

import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.FileStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ClubBannerRepository extends JpaRepository<ClubBannerMetadata, Integer> {

    @Query("SELECT b FROM ClubBannerMetadata b WHERE b.id = :id AND b.deleted = false")
    Optional<ClubBannerMetadata> findByIdAndDeletedFalse(@Param("id") Integer id);

    @Query("SELECT b FROM ClubBannerMetadata b WHERE b.status = :status AND b.deleted = false AND b.expiresAt < :cutoff")
    List<ClubBannerMetadata> findExpiredByStatus(@Param("status") FileStatus status,
                                                 @Param("cutoff") Instant cutoff, Pageable pageable);

    @Query("SELECT b FROM ClubBannerMetadata b WHERE b.status = 'FAILED' AND b.deleted = false")
    List<ClubBannerMetadata> findAllFailed(Pageable pageable);

    @Query("SELECT b FROM ClubBannerMetadata b WHERE b.clubId = :clubId AND b.deleted = false")
    List<ClubBannerMetadata> findAllByClubIdAndDeletedFalse(@Param("clubId") Integer clubId);

    Optional<ClubBannerMetadata> findFirstByClubIdAndDeletedFalseOrderByCreatedAtDesc(Integer clubId);

    Optional<ClubBannerMetadata> findFirstByClubIdOrderByCreatedAtDesc(Integer clubId);

    @Modifying
    @Query("UPDATE ClubBannerMetadata b SET b.status = 'COMPLETED', b.updatedAt = :updatedAt "
            + "WHERE b.id = :id AND b.status = 'PENDING' AND b.deleted = false")
    int updateStatusToCompletedIfPending(@Param("id") Integer id, @Param("updatedAt") Instant updatedAt);

    @Modifying
    @Query("UPDATE ClubBannerMetadata b SET b.status = 'FAILED' "
            + "WHERE b.id = :id AND b.status = 'PENDING' AND b.deleted = false")
    int markAsFailed(@Param("id") Integer id);
}
