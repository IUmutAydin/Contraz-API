package com.founder.userservice.repository.user;

import com.founder.userservice.entity.user.Token;
import com.founder.userservice.entity.user.TokenStatus;
import com.founder.userservice.entity.user.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TokenRepository extends JpaRepository<Token, Integer> {

    Optional<Token> findByTokenAndTypeAndStatus(String token, TokenType type, TokenStatus status);

    Optional<Token> findByUserIdAndStatus(Integer userId, TokenStatus status);

    List<Token> findByUserIdAndTypeAndStatus(Integer userId, TokenType type, TokenStatus status);
}
