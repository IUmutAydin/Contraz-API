package com.founder.userservice.service;

import com.founder.userservice.entity.user.TokenStatus;
import com.founder.userservice.repository.user.TokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

    private final TokenRepository tokenRepository;

    @Scheduled(cron = "0 0 */1 * * *")
    @Transactional
    public void cleanup() {
        LocalDateTime now = LocalDateTime.now();

        int expired = tokenRepository.expirePendingTokens(now);
        int deleted = tokenRepository.deleteByStatusInAndCreatedAtBefore(
                List.of(TokenStatus.EXPIRED, TokenStatus.USED, TokenStatus.REVOKED),
                now.minus(7, ChronoUnit.DAYS)
        );

        if (expired > 0 || deleted > 0) {
            log.info("Token cleanup: expired {} pending, deleted {} old tokens", expired, deleted);
        }
    }
}
