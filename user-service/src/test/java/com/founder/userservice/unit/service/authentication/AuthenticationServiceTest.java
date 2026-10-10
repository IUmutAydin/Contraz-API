package com.founder.userservice.unit.service.authentication;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

import com.founder.userservice.dto.request.authentication.AuthenticationRequest;
import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.authentication.RefreshToken;
import com.founder.userservice.entity.authentication.Token;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.authentication.TokenType;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.event.user.UserCreatedEvent;
import com.founder.userservice.event.user.UserUpdatedEvent;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.authentication.TokenRepository;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.security.JwtService;
import com.founder.userservice.service.authentication.AuthenticationService;
import com.founder.userservice.service.email.EmailService;
import com.founder.userservice.service.authentication.RefreshTokenService;
import com.founder.userservice.service.legal.LegalAcceptanceService;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private UserMapper userMapper;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private TokenRepository tokenRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private EventMapper eventMapper;
    @Mock
    private MinimumAgePolicy minimumAgePolicy;
    @Mock
    private LegalAcceptanceService legalAcceptanceService;

    @InjectMocks
    private AuthenticationService authenticationService;

    @Test
    void register_success() throws Exception {
        var request = new RegistrationRequest("John", "Doe", "johndoe", LocalDate.of(1995, 5, 15), "john@example.com", "Password123!");
        var role = Role.builder().id(1).name("USER").build();
        var user = User.builder()
                .id(1)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .email("john@example.com")
                .build();

        when(userRepository.existsByEmail("john@example.com")).thenReturn(false);
        when(userRepository.existsByUserName("johndoe")).thenReturn(false);
        when(roleRepository.findByName("USER")).thenReturn(Optional.of(role));
        when(userMapper.toUser(request)).thenReturn(user);
        when(passwordEncoder.encode("Password123!")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(eventMapper.toUserCreatedEvent(user)).thenReturn(new UserCreatedEvent(1, "john@example.com", "John", "Doe", null, false));

        authenticationService.register(request);

        verify(userRepository).save(argThat(u ->
                !u.isEnabled() &&
                !u.isAccountLocked() &&
                u.getRoles().contains(role)
        ));
        verify(userProfileRepository).save(any(com.founder.userservice.entity.profile.UserProfile.class));
        verify(tokenRepository).save(any(Token.class));
        verify(emailService).sendActivationEmail(eq("john@example.com"), anyString());
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_CREATED), any());
    }

    @Test
    void register_duplicateEmail_throwsException() {
        var request = new RegistrationRequest("John", "Doe", "johndoe", LocalDate.of(1995, 5, 15), "john@example.com", "Password123!");
        when(userRepository.existsByEmail("john@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(UserException.class)
                .hasMessage("User already exists");

        verify(userRepository, never()).save(any());
    }

    @Test
    void register_underageUserIsRejectedBeforeAnyRegistrationSideEffect() {
        var request = new RegistrationRequest(
                "John", "Doe", "johndoe", LocalDate.of(2008, 10, 11), "john@example.com", "Password123!");
        doThrow(new LegalException(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET))
                .when(minimumAgePolicy).requireAdult(request.birthDate());

        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET);

        verifyNoInteractions(userRepository, userProfileRepository, roleRepository, tokenRepository,
                passwordEncoder, emailService, outboxHelper, legalAcceptanceService);
    }

    @Test
    void register_duplicateUserName_throwsException() {
        var request = new RegistrationRequest("John", "Doe", "johndoe", LocalDate.of(1995, 5, 15), "john@example.com", "Password123!");
        when(userRepository.existsByEmail("john@example.com")).thenReturn(false);
        when(userRepository.existsByUserName("johndoe")).thenReturn(true);

        assertThatThrownBy(() -> authenticationService.register(request))
                .isInstanceOf(UserException.class)
                .hasMessage("User already exists");

        verify(userRepository, never()).save(any());
    }

    @Test
    void authenticate_success() {
        var request = new AuthenticationRequest("john@example.com", "Password123");
        var user = User.builder()
                .id(1)
                .email("john@example.com")
                .firstName("John")
                .lastName("Doe")
                .roles(List.of())
                .build();
        var auth = mock(Authentication.class);
        var refreshToken = RefreshToken.builder()
                .id(1)
                .token("rt-uuid")
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(auth);
        when(auth.getPrincipal()).thenReturn(user);
        when(jwtService.generateToken(anyMap(), eq(user))).thenReturn("jwt-token");
        when(refreshTokenService.create(user)).thenReturn(refreshToken);
        when(userMapper.toRoleNames(user.getRoles())).thenReturn(List.of("USER", "MODERATOR"));

        var response = authenticationService.authenticate(request);

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.refreshToken()).isEqualTo("rt-uuid");
        assertThat(response.roles()).containsExactly("USER", "MODERATOR");
        verify(refreshTokenService).create(user);
    }

    @Test
    void authenticate_underageUserDoesNotCreateSession() {
        var request = new AuthenticationRequest("john@example.com", "Password123!");
        var user = User.builder().id(1).email("john@example.com").build();
        var auth = mock(Authentication.class);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(auth.getPrincipal()).thenReturn(user);
        doThrow(new LegalException(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET))
                .when(minimumAgePolicy).requireAdult(null);

        assertThatThrownBy(() -> authenticationService.authenticate(request))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET);

        verify(refreshTokenService, never()).create(any());
        verifyNoInteractions(jwtService);
    }

    @Test
    void authenticate_deactivatedUser_reactivatesAndPublishesEvent() {
        var request = new AuthenticationRequest("john@example.com", "Password123");
        var user = User.builder()
                .id(1)
                .email("john@example.com")
                .firstName("John")
                .lastName("Doe")
                .roles(List.of())
                .enabled(false)
                .accountStatus(AccountStatus.DEACTIVATED)
                .build();
        var auth = mock(Authentication.class);
        var refreshToken = RefreshToken.builder()
                .id(1)
                .token("rt-uuid")
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(auth);
        when(auth.getPrincipal()).thenReturn(user);
        when(jwtService.generateToken(anyMap(), eq(user))).thenReturn("jwt-token");
        when(refreshTokenService.create(user)).thenReturn(refreshToken);
        when(userMapper.toRoleNames(user.getRoles())).thenReturn(List.of("USER"));

        var response = authenticationService.authenticate(request);

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(user.getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(user.isEnabled()).isTrue();
        verify(userRepository).save(user);
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_REACTIVATED), any());
    }

    @Test
    void refreshToken_success() {
        var user = User.builder()
                .id(1)
                .email("john@example.com")
                .firstName("John")
                .lastName("Doe")
                .roles(List.of())
                .build();
        var rotatedToken = RefreshToken.builder()
                .id(2)
                .token("new-rt-uuid")
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        when(refreshTokenService.validateAndRotate("old-rt-uuid")).thenReturn(rotatedToken);
        when(jwtService.generateToken(anyMap(), eq(user))).thenReturn("new-jwt");
        when(userMapper.toRoleNames(user.getRoles())).thenReturn(List.of());

        var response = authenticationService.refreshToken("old-rt-uuid");

        assertThat(response.token()).isEqualTo("new-jwt");
        assertThat(response.refreshToken()).isEqualTo("new-rt-uuid");
        assertThat(response.roles()).isEmpty();
        verify(refreshTokenService).validateAndRotate("old-rt-uuid");
    }

    @Test
    void refreshToken_invalidToken_throwsException() {
        when(refreshTokenService.validateAndRotate("invalid"))
                .thenThrow(new AuthenticationException(BusinessErrorCodes.REFRESH_TOKEN_INVALID));

        assertThatThrownBy(() -> authenticationService.refreshToken("invalid"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Refresh token is invalid or expired");
    }

    @Test
    void logout_success() {
        authenticationService.logout("rt-uuid");
        verify(refreshTokenService).revoke("rt-uuid");
    }

    @Test
    void activate_success() {
        var user = User.builder().id(1).email("john@example.com").enabled(false).build();
        var token = Token.builder()
                .id(1)
                .token("123456")
                .type(TokenType.ACTIVATION)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();

        when(tokenRepository.findByTokenAndTypeAndStatus("123456", TokenType.ACTIVATION, TokenStatus.PENDING))
                .thenReturn(Optional.of(token));
        when(userRepository.save(any(User.class))).thenReturn(user);
        when(tokenRepository.save(any(Token.class))).thenReturn(token);
        when(eventMapper.toUserUpdatedEvent(any(User.class))).thenReturn(new UserUpdatedEvent(1, "john@example.com", null, null, null, true));

        authenticationService.activate("123456", "john@example.com");

        assertThat(user.isEnabled()).isTrue();
        assertThat(token.getStatus()).isEqualTo(TokenStatus.USED);
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_UPDATED), any());
    }

    @Test
    void activate_invalidToken_throwsException() {
        when(tokenRepository.findByTokenAndTypeAndStatus("999999", TokenType.ACTIVATION, TokenStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.activate("999999", "john@example.com"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");
    }

    @Test
    void activate_expiredToken_throwsException() {
        var user = User.builder().id(1).email("john@example.com").build();
        var token = Token.builder()
                .id(1)
                .token("123456")
                .type(TokenType.ACTIVATION)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now().minusMinutes(20))
                .expiresAt(LocalDateTime.now().minusMinutes(10))
                .user(user)
                .build();

        when(tokenRepository.findByTokenAndTypeAndStatus("123456", TokenType.ACTIVATION, TokenStatus.PENDING))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> authenticationService.activate("123456", "john@example.com"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");

        assertThat(token.getStatus()).isEqualTo(TokenStatus.EXPIRED);
        verify(tokenRepository).save(token);
    }

    @Test
    void resendActivation_success() throws Exception {
        var user = User.builder().id(1).email("john@example.com").enabled(false).build();

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findByUserIdAndTypeAndStatus(eq(1), eq(TokenType.ACTIVATION), eq(TokenStatus.PENDING)))
                .thenReturn(List.of());

        authenticationService.resendActivation("john@example.com");

        verify(tokenRepository).save(any(Token.class));
        verify(emailService).sendActivationEmail(eq("john@example.com"), anyString());
    }

    @Test
    void resendActivation_alreadyActivated_throwsException() {
        var user = User.builder().id(1).email("john@example.com").enabled(true)
                .accountStatus(AccountStatus.ACTIVE).build();

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authenticationService.resendActivation("john@example.com"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Account is already activated");
    }

    @Test
    void resendActivation_userNotFound_throwsException() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.resendActivation("nobody@example.com"))
                .isInstanceOf(org.springframework.security.core.userdetails.UsernameNotFoundException.class);
    }

    @Test
    void forgotPassword_success() throws Exception {
        var user = User.builder().id(1).email("john@example.com").password("existing-hash").build();

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findByUserIdAndTypeAndStatus(eq(1), eq(TokenType.PASSWORD_RESET), eq(TokenStatus.PENDING)))
                .thenReturn(List.of());
        when(tokenRepository.existsByTokenAndTypeAndStatus(anyString(), eq(TokenType.PASSWORD_RESET), eq(TokenStatus.PENDING)))
                .thenReturn(false);
        when(tokenRepository.save(any(Token.class))).thenAnswer(inv -> inv.getArgument(0));

        authenticationService.forgotPassword("john@example.com");

        verify(tokenRepository).save(any(Token.class));
        verify(emailService).sendPasswordResetEmail(eq("john@example.com"), anyString());
    }

    @Test
    void forgotPassword_revokesExistingToken() throws Exception {
        var user = User.builder().id(1).email("john@example.com").password("existing-hash").build();
        var existingToken = Token.builder()
                .id(99)
                .token("111111")
                .type(TokenType.PASSWORD_RESET)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findByUserIdAndTypeAndStatus(eq(1), eq(TokenType.PASSWORD_RESET), eq(TokenStatus.PENDING)))
                .thenReturn(List.of(existingToken));
        when(tokenRepository.existsByTokenAndTypeAndStatus(anyString(), eq(TokenType.PASSWORD_RESET), eq(TokenStatus.PENDING)))
                .thenReturn(false);
        when(tokenRepository.save(any(Token.class))).thenAnswer(inv -> inv.getArgument(0));

        authenticationService.forgotPassword("john@example.com");

        assertThat(existingToken.getStatus()).isEqualTo(TokenStatus.REVOKED);
        verify(tokenRepository, atLeast(2)).save(any(Token.class));
        verify(emailService).sendPasswordResetEmail(eq("john@example.com"), anyString());
    }

    @Test
    void forgotPassword_emailNotFound_silentlyReturns() throws Exception {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        authenticationService.forgotPassword("nobody@example.com");

        verify(tokenRepository, never()).save(any(Token.class));
        verify(emailService, never()).sendPasswordResetEmail(anyString(), anyString());
    }

    @Test
    void forgotPassword_sendsUniqueCode() throws Exception {
        var user = User.builder().id(1).email("john@example.com").password("existing-hash").build();

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findByUserIdAndTypeAndStatus(eq(1), eq(TokenType.PASSWORD_RESET), eq(TokenStatus.PENDING)))
                .thenReturn(List.of());
        when(tokenRepository.existsByTokenAndTypeAndStatus(anyString(), eq(TokenType.PASSWORD_RESET), eq(TokenStatus.PENDING)))
                .thenReturn(true, false);
        when(tokenRepository.save(any(Token.class))).thenAnswer(inv -> inv.getArgument(0));

        authenticationService.forgotPassword("john@example.com");

        verify(emailService).sendPasswordResetEmail(eq("john@example.com"), anyString());
    }

    @Test
    void resetPassword_success() {
        var user = User.builder().id(1).email("john@example.com").password("oldHash").build();
        var token = Token.builder()
                .id(1)
                .token("123456")
                .type(TokenType.PASSWORD_RESET)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();

        when(tokenRepository.findByTokenAndTypeAndStatus("123456", TokenType.PASSWORD_RESET, TokenStatus.PENDING))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.encode("NewStr0ng!Pass")).thenReturn("encodedNewPassword");
        when(userRepository.save(any(User.class))).thenReturn(user);

        authenticationService.resetPassword("123456", "NewStr0ng!Pass");

        assertThat(user.getPassword()).isEqualTo("encodedNewPassword");
        assertThat(token.getStatus()).isEqualTo(TokenStatus.USED);
        assertThat(token.getValidatedAt()).isNotNull();
    }

    @Test
    void resetPassword_invalidToken_throwsException() {
        when(tokenRepository.findByTokenAndTypeAndStatus("999999", TokenType.PASSWORD_RESET, TokenStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.resetPassword("999999", "NewStr0ng!Pass"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");
    }

    @Test
    void resetPassword_expiredToken_throwsException() {
        var user = User.builder().id(1).email("john@example.com").build();
        var token = Token.builder()
                .id(1)
                .token("123456")
                .type(TokenType.PASSWORD_RESET)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now().minusMinutes(20))
                .expiresAt(LocalDateTime.now().minusMinutes(10))
                .user(user)
                .build();

        when(tokenRepository.findByTokenAndTypeAndStatus("123456", TokenType.PASSWORD_RESET, TokenStatus.PENDING))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> authenticationService.resetPassword("123456", "NewStr0ng!Pass"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");

        assertThat(token.getStatus()).isEqualTo(TokenStatus.EXPIRED);
        verify(tokenRepository).save(token);
    }

    @Test
    void resetPassword_tokenAlreadyUsed_throwsException() {
        when(tokenRepository.findByTokenAndTypeAndStatus("123456", TokenType.PASSWORD_RESET, TokenStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.resetPassword("123456", "NewStr0ng!Pass"))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");
    }
}
