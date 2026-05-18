package com.founder.userservice.repository.user;

import com.founder.userservice.entity.user.Token;
import com.founder.userservice.entity.user.TokenStatus;
import com.founder.userservice.entity.user.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TokenRepository extends JpaRepository<Token, Integer> {

    boolean existsByTokenAndTypeAndStatus(String token, TokenType type, TokenStatus status);

    Optional<Token> findByTokenAndTypeAndStatus(String token, TokenType type, TokenStatus status);

    Optional<Token> findByUserIdAndStatus(Integer userId, TokenStatus status);

    List<Token> findByUserIdAndTypeAndStatus(Integer userId, TokenType type, TokenStatus status);

    @Modifying
    @Query("UPDATE Token t SET t.status = 'EXPIRED' WHERE t.status = 'PENDING' AND t.expiresAt < :now")
    int expirePendingTokens(@Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM Token t WHERE t.status IN :statuses AND t.createdAt < :cutoff")
    int deleteByStatusInAndCreatedAtBefore(@Param("statuses") List<TokenStatus> statuses, @Param("cutoff") LocalDateTime cutoff);
}
