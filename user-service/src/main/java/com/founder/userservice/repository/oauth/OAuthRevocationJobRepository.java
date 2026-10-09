package com.founder.userservice.repository.oauth;

import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface OAuthRevocationJobRepository extends JpaRepository<OAuthRevocationJob, Integer> {

    @Query(value = """
            SELECT *
            FROM oauth_revocation_jobs
            WHERE next_attempt_at <= :now
              AND expires_at > :now
              AND (lease_until IS NULL OR lease_until < :now)
            ORDER BY next_attempt_at, id
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OAuthRevocationJob> findReadyForLease(@Param("now") Instant now, @Param("limit") int limit);

    @Modifying
    @Query("DELETE FROM OAuthRevocationJob job WHERE job.expiresAt <= :now")
    int deleteExpired(@Param("now") Instant now);
}
