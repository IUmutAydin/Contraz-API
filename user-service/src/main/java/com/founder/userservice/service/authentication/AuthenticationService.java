package com.founder.userservice.service.authentication;

import com.founder.userservice.dto.request.authentication.AuthenticationRequest;
import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.authentication.Token;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.authentication.TokenType;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.authentication.TokenRepository;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.security.JwtService;
import com.founder.userservice.service.email.EmailService;
import com.founder.userservice.service.legal.LegalAcceptanceService;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;

import static com.founder.userservice.entity.authentication.TokenType.ACTIVATION;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthenticationService {

    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final TokenRepository tokenRepository;
    private final EmailService emailService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final OutboxHelper outboxHelper;
    private final EventMapper eventMapper;
    private final MinimumAgePolicy minimumAgePolicy;
    private final LegalAcceptanceService legalAcceptanceService;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Transactional
    public void register(RegistrationRequest request) {
        minimumAgePolicy.requireAdult(request.birthDate());
        var acceptedDocuments = legalAcceptanceService.validateRegistrationAcceptance(request.legalAcceptance());

        if (userRepository.existsByEmail(request.email())) {
            throw new UserException(USER_ALREADY_EXISTS);
        }

        if (userRepository.existsByUserName(request.userName())) {
            throw new UserException(USER_ALREADY_EXISTS);
        }

        var userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> {
                    log.error("Required USER role is not configured");
                    return new UserException(USER_ROLE_NOT_CONFIGURED);
                });

        User user = userMapper.toUser(request);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRoles(List.of(userRole));
        user.setAccountLocked(false);
        user.setEnabled(false);
        user.setAccountStatus(AccountStatus.PENDING_ACTIVATION);

        userRepository.save(user);
        userProfileRepository.save(UserProfile.builder().user(user).build());
        legalAcceptanceService.recordAcceptedDocuments(user, acceptedDocuments);
        generateAndSendToken(user, ACTIVATION);
        outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_CREATED,
                eventMapper.toUserCreatedEvent(user));
    }

    @Transactional
    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        var existingUser = userRepository.findByEmail(request.email()).orElse(null);
        if (existingUser != null && existingUser.getAccountStatus() == AccountStatus.PENDING_ACTIVATION) {
            throw new AuthenticationException(ACCOUNT_PENDING_ACTIVATION);
        }

        var auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email(),
                        request.password()
                )
        );

        var user = (User) auth.getPrincipal();
        minimumAgePolicy.requireAdult(user.getBirthDate());
        return createSession(user);
    }

    @Transactional
    public AuthenticationResponse authenticateOAuth(User user) {
        minimumAgePolicy.requireAdult(user.getBirthDate());
        if (user.getAccountStatus() == AccountStatus.PENDING_ACTIVATION) {
            throw new AuthenticationException(ACCOUNT_PENDING_ACTIVATION);
        }
        if (user.getAccountLockedUntil() != null && user.isAccountNonLocked()) {
            user.setAccountLocked(false);
            user.setAccountLockedUntil(null);
            userRepository.save(user);
        }
        if (!user.isAccountNonLocked()) {
            throw new AuthenticationException(ACCOUNT_LOCKED);
        }
        if (user.getAccountStatus() != AccountStatus.DEACTIVATED && !user.isEnabled()) {
            throw new AuthenticationException(ACCOUNT_DISABLED);
        }
        return createSession(user);
    }

    private AuthenticationResponse createSession(User user) {
        if (user.getAccountStatus() == AccountStatus.DEACTIVATED) {
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setEnabled(true);
            userRepository.save(user);
            outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_REACTIVATED,
                eventMapper.toUserReactivatedEvent(user));
        }

        var claims = new HashMap<String, Object>();
        claims.put("fullname", user.fullName());

        var jwtToken = jwtService.generateToken(claims, user);
        var refreshToken = refreshTokenService.create(user);
        return new AuthenticationResponse(jwtToken, refreshToken.getToken(), userMapper.toRoleNames(user.getRoles()));
    }

    @Transactional
    public AuthenticationResponse refreshToken(String refreshTokenStr) {
        var refreshToken = refreshTokenService.validateAndRotate(refreshTokenStr);
        var user = refreshToken.getUser();

        var claims = new HashMap<String, Object>();
        claims.put("fullname", user.fullName());

        var jwtToken = jwtService.generateToken(claims, user);
        return new AuthenticationResponse(jwtToken, refreshToken.getToken(), userMapper.toRoleNames(user.getRoles()));
    }

    public void logout(String refreshTokenStr) {
        refreshTokenService.revoke(refreshTokenStr);
    }

    @Transactional
    public void activate(String code, String email) {
        var token = validateToken(code, ACTIVATION, email);
        var user = token.getUser();

        user.setEnabled(true);
        user.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(user);

        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);

        outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));
    }

    @Transactional
    public void resendActivation(String email) {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (user.getAccountStatus() != AccountStatus.PENDING_ACTIVATION) {
            throw new AuthenticationException(ACCOUNT_ALREADY_ACTIVATED);
        }

        generateAndSendToken(user, ACTIVATION);
    }

    private String generateAndSendToken(User user, TokenType type) {
        tokenRepository.findByUserIdAndTypeAndStatus(user.getId(), type, TokenStatus.PENDING)
                .forEach(t -> {
                    t.setStatus(TokenStatus.REVOKED);
                    tokenRepository.save(t);
                });
        String code = generateUniqueCode(type);

        var token = Token.builder()
                .token(code)
                .type(type)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();

        tokenRepository.save(token);
        emailService.sendActivationEmail(user.getEmail(), code);
        return code;
    }

    private Token validateToken(String code, TokenType expectedType, String email) {
        var token = tokenRepository.findByTokenAndTypeAndStatus(code, expectedType, TokenStatus.PENDING)
                .orElseThrow(() -> new AuthenticationException(VERIFICATION_TOKEN_INVALID));

        if (!token.getUser().getEmail().equals(email)) {
            throw new AuthenticationException(VERIFICATION_TOKEN_INVALID);
        }

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new AuthenticationException(VERIFICATION_TOKEN_INVALID);
        }

        return token;
    }

    private String generateUniqueCode(TokenType type) {
        for (int attempt = 0; attempt < 10; attempt++) {
            var code = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                code.append(SECURE_RANDOM.nextInt(0, 10));
            }
            if (!tokenRepository.existsByTokenAndTypeAndStatus(code.toString(), type, TokenStatus.PENDING)) {
                return code.toString();
            }
        }
        log.error("Failed to generate a unique verification token after 10 attempts");
        throw new AuthenticationException(SERVER_ERROR);
    }

    @Transactional
    public void forgotPassword(String email) {
        var userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            return;
        }

        var user = userOpt.get();
        if (user.getPassword() == null) {
            return;
        }
        tokenRepository.findByUserIdAndTypeAndStatus(user.getId(), TokenType.PASSWORD_RESET, TokenStatus.PENDING)
                .forEach(t -> {
                    t.setStatus(TokenStatus.REVOKED);
                    tokenRepository.save(t);
                });

        String code = generateUniqueCode(TokenType.PASSWORD_RESET);
        var token = Token.builder()
                .token(code)
                .type(TokenType.PASSWORD_RESET)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();

        tokenRepository.save(token);
        emailService.sendPasswordResetEmail(user.getEmail(), code);
    }

    @Transactional
    public void resetPassword(String tokenCode, String newPassword) {
        var token = tokenRepository.findByTokenAndTypeAndStatus(tokenCode, TokenType.PASSWORD_RESET, TokenStatus.PENDING)
                .orElseThrow(() -> new AuthenticationException(VERIFICATION_TOKEN_INVALID));

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new AuthenticationException(VERIFICATION_TOKEN_INVALID);
        }

        var user = token.getUser();
        if (user.getPassword() == null) {
            throw new AuthenticationException(PASSWORD_AUTHENTICATION_REQUIRED);
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);
        refreshTokenService.revokeAll(user.getId());
    }
}
