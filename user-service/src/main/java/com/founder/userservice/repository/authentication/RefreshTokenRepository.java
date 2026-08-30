package com.founder.userservice.repository.authentication;

import com.founder.userservice.entity.authentication.RefreshToken;
import com.founder.userservice.entity.authentication.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.time.LocalDateTime;
import java.util.List;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Integer> {

    Optional<RefreshToken> findByTokenAndStatus(String token, TokenStatus status);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.status = :revoked WHERE rt.user.id = :userId AND rt.status = :pending")
    void revokeAllByUserId(@Param("userId") Integer userId, @Param("revoked") TokenStatus revoked, @Param("pending") TokenStatus pending);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.status = :expired WHERE rt.status = :pending AND rt.expiresAt < :now")
    int expirePendingTokens(@Param("now") LocalDateTime now,
                            @Param("expired") TokenStatus expired,
                            @Param("pending") TokenStatus pending);

    @Modifying
    @Query("DELETE FROM RefreshToken rt WHERE rt.status IN :statuses AND rt.createdAt < :cutoff")
    int deleteByStatusInAndCreatedAtBefore(@Param("statuses") List<TokenStatus> statuses,
                                           @Param("cutoff") LocalDateTime cutoff);
}
