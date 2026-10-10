package com.founder.userservice.service.authentication;

import com.founder.userservice.entity.authentication.RefreshToken;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.repository.authentication.RefreshTokenRepository;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.founder.userservice.entity.authentication.TokenStatus.PENDING;
import static com.founder.userservice.entity.authentication.TokenStatus.REVOKED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.ACCOUNT_DISABLED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.ACCOUNT_LOCKED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.REFRESH_TOKEN_INVALID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final MinimumAgePolicy minimumAgePolicy;

    @Value("${jwt.refresh-expiration}")
    private long refreshExpiration;

    @Transactional
    public RefreshToken create(User user) {
        refreshTokenRepository.revokeAllByUserId(user.getId(), REVOKED, PENDING);
        log.info("Revoked existing refresh tokens for user {}", user.getId());

        var token = RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .expiresAt(LocalDateTime.now().plusSeconds(refreshExpiration / 1000))
                .user(user)
                .build();

        return refreshTokenRepository.save(token);
    }

    @Transactional
    public RefreshToken validateAndRotate(String tokenStr) {
        var token = refreshTokenRepository.findByTokenAndStatus(tokenStr, TokenStatus.PENDING)
                .orElseThrow(() -> new AuthenticationException(REFRESH_TOKEN_INVALID));

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            refreshTokenRepository.save(token);
            throw new AuthenticationException(REFRESH_TOKEN_INVALID);
        }

        var user = token.getUser();
        minimumAgePolicy.requireAdult(user.getBirthDate());
        if (user.getAccountStatus() == AccountStatus.DEACTIVATED || !user.isEnabled()) {
            token.setStatus(REVOKED);
            refreshTokenRepository.save(token);
            throw new AuthenticationException(ACCOUNT_DISABLED);
        }
        if (!user.isAccountNonLocked()) {
            token.setStatus(REVOKED);
            refreshTokenRepository.save(token);
            throw new AuthenticationException(ACCOUNT_LOCKED);
        }
        if (user.getAccountLockedUntil() != null) {
            user.setAccountLocked(false);
            user.setAccountLockedUntil(null);
        }

        token.setStatus(TokenStatus.USED);
        refreshTokenRepository.save(token);

        var newToken = RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .expiresAt(LocalDateTime.now().plusSeconds(refreshExpiration / 1000))
                .user(token.getUser())
                .build();

        log.info("Rotated refresh token for user {}", token.getUser().getId());
        return refreshTokenRepository.save(newToken);
    }

    @Transactional
    public void revoke(String tokenStr) {
        var token = refreshTokenRepository.findByTokenAndStatus(tokenStr, TokenStatus.PENDING)
                .orElseThrow(() -> new AuthenticationException(REFRESH_TOKEN_INVALID));

        token.setStatus(TokenStatus.REVOKED);
        refreshTokenRepository.save(token);
        log.info("Revoked refresh token for user {}", token.getUser().getId());
    }

    @Transactional
    public void revokeAll(Integer userId) {
        refreshTokenRepository.revokeAllByUserId(userId, REVOKED, PENDING);
        log.info("Revoked all refresh tokens for user {}", userId);
    }
}
