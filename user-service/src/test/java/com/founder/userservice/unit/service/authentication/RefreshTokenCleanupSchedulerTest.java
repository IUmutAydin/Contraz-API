package com.founder.userservice.unit.service.authentication;

import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.repository.authentication.RefreshTokenRepository;
import com.founder.userservice.service.authentication.RefreshTokenCleanupScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupSchedulerTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenCleanupScheduler scheduler;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(scheduler, "refreshTokenRetentionDays", 7);
    }

    @Test
    void cleanup_expiresPendingAndDeletesOldTerminalTokens() {
        when(refreshTokenRepository.expirePendingTokens(any(LocalDateTime.class),
                eq(TokenStatus.EXPIRED), eq(TokenStatus.PENDING))).thenReturn(2);
        when(refreshTokenRepository.deleteByStatusInAndCreatedAtBefore(
                eq(List.of(TokenStatus.EXPIRED, TokenStatus.USED, TokenStatus.REVOKED)),
                any(LocalDateTime.class))).thenReturn(3);

        scheduler.cleanup();

        verify(refreshTokenRepository).expirePendingTokens(any(LocalDateTime.class),
                eq(TokenStatus.EXPIRED), eq(TokenStatus.PENDING));
        verify(refreshTokenRepository).deleteByStatusInAndCreatedAtBefore(
                eq(List.of(TokenStatus.EXPIRED, TokenStatus.USED, TokenStatus.REVOKED)),
                any(LocalDateTime.class));
    }
}
