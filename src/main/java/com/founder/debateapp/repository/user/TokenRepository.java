package com.founder.debateapp.repository.user;

import com.founder.debateapp.entity.user.Token;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TokenRepository extends JpaRepository<Token, Integer> {

    Token findByToken(String token);
}
