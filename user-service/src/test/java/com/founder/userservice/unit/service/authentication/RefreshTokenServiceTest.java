package com.founder.userservice.unit.service.authentication;

import com.founder.userservice.entity.authentication.RefreshToken;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.repository.authentication.RefreshTokenRepository;
import com.founder.userservice.service.authentication.RefreshTokenService;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.founder.userservice.entity.authentication.TokenStatus.PENDING;
import static com.founder.userservice.entity.authentication.TokenStatus.REVOKED;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private MinimumAgePolicy minimumAgePolicy;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private final User user = User.builder().id(1).email("john@example.com")
            .enabled(true).accountStatus(AccountStatus.ACTIVE).build();

    @Test
    void create_revokesExistingAndSavesNew() {
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = refreshTokenService.create(user);

        verify(refreshTokenRepository).revokeAllByUserId(1, REVOKED, PENDING);
        assertThat(result.getToken()).isNotNull();
        assertThat(result.getStatus()).isEqualTo(TokenStatus.PENDING);
        assertThat(result.getUser()).isEqualTo(user);
        assertThat(result.getExpiresAt()).isAfter(LocalDateTime.now().minusSeconds(1));
    }

    @Test
    void validateAndRotate_validToken_returnsNewToken() {
        var oldToken = RefreshToken.builder()
                .id(1)
                .token("old-uuid")
                .status(TokenStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .user(user)
                .build();

        when(refreshTokenRepository.findByTokenAndStatus("old-uuid", TokenStatus.PENDING))
                .thenReturn(Optional.of(oldToken));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = refreshTokenService.validateAndRotate("old-uuid");

        assertThat(oldToken.getStatus()).isEqualTo(TokenStatus.USED);
        assertThat(result.getToken()).isNotNull();
        assertThat(result.getToken()).isNotEqualTo("old-uuid");
        assertThat(result.getStatus()).isEqualTo(TokenStatus.PENDING);
        assertThat(result.getUser()).isEqualTo(user);
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void validateAndRotate_deactivatedUser_revokesTokenAndThrowsAccountDisabled() {
        user.setAccountStatus(AccountStatus.DEACTIVATED);
        user.setEnabled(false);
        var token = RefreshToken.builder()
                .id(1)
                .token("deactivated-uuid")
                .status(TokenStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .user(user)
                .build();

        when(refreshTokenRepository.findByTokenAndStatus("deactivated-uuid", TokenStatus.PENDING))
                .thenReturn(Optional.of(token));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> refreshTokenService.validateAndRotate("deactivated-uuid"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Account is disabled");

        assertThat(token.getStatus()).isEqualTo(TokenStatus.REVOKED);
        verify(refreshTokenRepository).save(token);
    }

    @Test
    void validateAndRotate_invalidToken_throwsException() {
        when(refreshTokenRepository.findByTokenAndStatus("invalid", TokenStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenService.validateAndRotate("invalid"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Refresh token is invalid or expired");
    }

    @Test
    void validateAndRotate_underageUserDoesNotRotateRefreshToken() {
        var token = RefreshToken.builder()
                .id(1)
                .token("underage-uuid")
                .status(TokenStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .user(user)
                .build();
        when(refreshTokenRepository.findByTokenAndStatus("underage-uuid", TokenStatus.PENDING))
                .thenReturn(Optional.of(token));
        doThrow(new LegalException(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET))
                .when(minimumAgePolicy).requireAdult(null);

        assertThatThrownBy(() -> refreshTokenService.validateAndRotate("underage-uuid"))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET);

        assertThat(token.getStatus()).isEqualTo(TokenStatus.PENDING);
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void validateAndRotate_expiredToken_throwsException() {
        var expiredToken = RefreshToken.builder()
                .id(1)
                .token("expired-uuid")
                .status(TokenStatus.PENDING)
                .expiresAt(LocalDateTime.now().minusDays(1))
                .user(user)
                .build();

        when(refreshTokenRepository.findByTokenAndStatus("expired-uuid", TokenStatus.PENDING))
                .thenReturn(Optional.of(expiredToken));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> refreshTokenService.validateAndRotate("expired-uuid"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Refresh token is invalid or expired");

        assertThat(expiredToken.getStatus()).isEqualTo(TokenStatus.EXPIRED);
    }

    @Test
    void revoke_validToken_revokesIt() {
        var token = RefreshToken.builder()
                .id(1)
                .token("rt-uuid")
                .status(TokenStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .user(user)
                .build();

        when(refreshTokenRepository.findByTokenAndStatus("rt-uuid", TokenStatus.PENDING))
                .thenReturn(Optional.of(token));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        refreshTokenService.revoke("rt-uuid");

        assertThat(token.getStatus()).isEqualTo(TokenStatus.REVOKED);
        verify(refreshTokenRepository).save(token);
    }

    @Test
    void revoke_invalidToken_throwsException() {
        when(refreshTokenRepository.findByTokenAndStatus("invalid", TokenStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenService.revoke("invalid"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Refresh token is invalid or expired");
    }

    @Test
    void revokeAll_revokesAllPendingTokens() {
        refreshTokenService.revokeAll(1);

        verify(refreshTokenRepository).revokeAllByUserId(1, REVOKED, PENDING);
    }
}
