package com.founder.userservice.service.authentication;

import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.repository.authentication.TokenRepository;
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
public class TokenCleanupScheduler {

    @Value("${user.scheduler.token-retention-days:7}")
    private int tokenRetentionDays;

    private final TokenRepository tokenRepository;

    @Scheduled(fixedDelayString = "${user.scheduler.token-cleanup-interval-ms:3600000}")
    @Transactional
    public void cleanup() {
        LocalDateTime now = LocalDateTime.now();

        int expired = tokenRepository.expirePendingTokens(now);
        int deleted = tokenRepository.deleteByStatusInAndCreatedAtBefore(
                List.of(TokenStatus.EXPIRED, TokenStatus.USED, TokenStatus.REVOKED),
                now.minus(tokenRetentionDays, ChronoUnit.DAYS)
        );

        if (expired > 0 || deleted > 0) {
            log.info("Token cleanup: expired {} pending, deleted {} old tokens", expired, deleted);
        }
    }
}
