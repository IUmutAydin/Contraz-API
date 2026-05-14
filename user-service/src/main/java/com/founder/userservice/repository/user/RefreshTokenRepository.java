package com.founder.userservice.repository.user;

import com.founder.userservice.entity.user.RefreshToken;
import com.founder.userservice.entity.user.TokenStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Integer> {

    Optional<RefreshToken> findByTokenAndStatus(String token, TokenStatus status);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.status = :revoked WHERE rt.user.id = :userId AND rt.status = :pending")
    void revokeAllByUserId(@Param("userId") Integer userId, @Param("revoked") TokenStatus revoked, @Param("pending") TokenStatus pending);
}
