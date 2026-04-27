package com.founder.debateapp.repository.user;

import com.founder.debateapp.entity.user.Token;
import com.founder.debateapp.entity.user.TokenStatus;
import com.founder.debateapp.entity.user.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TokenRepository extends JpaRepository<Token, Integer> {

    Optional<Token> findByToken(String token);

    Optional<Token> findByUserIdAndStatus(Integer userId, TokenStatus status);

    Optional<Token> findByTokenAndTypeAndStatus(String token, TokenType tokenType, TokenStatus status);
}
