package com.founder.userservice.service.authentication;

import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.repository.authentication.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenCleanupScheduler {

    @Value("${user.scheduler.refresh-token-retention-days:7}")
    private int refreshTokenRetentionDays;

    private final RefreshTokenRepository refreshTokenRepository;

    @Scheduled(fixedDelayString = "${user.scheduler.refresh-token-cleanup-interval-ms:3600000}")
    @Transactional
    public void cleanup() {
        var now = LocalDateTime.now();
        var expired = refreshTokenRepository.expirePendingTokens(
                now, TokenStatus.EXPIRED, TokenStatus.PENDING);
        var deleted = refreshTokenRepository.deleteByStatusInAndCreatedAtBefore(
                List.of(TokenStatus.EXPIRED, TokenStatus.USED, TokenStatus.REVOKED),
                now.minus(refreshTokenRetentionDays, ChronoUnit.DAYS));

        if (expired > 0 || deleted > 0) {
            log.info("Refresh token cleanup: expired {} pending, deleted {} old tokens", expired, deleted);
        }
    }
}
