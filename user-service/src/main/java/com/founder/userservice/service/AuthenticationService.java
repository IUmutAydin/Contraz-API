package com.founder.userservice.service;

import com.founder.userservice.dto.request.AuthenticationRequest;
import com.founder.userservice.dto.request.RegistrationRequest;
import com.founder.userservice.dto.response.AuthenticationResponse;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.user.Token;
import com.founder.userservice.entity.user.TokenStatus;
import com.founder.userservice.entity.user.TokenType;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.UserProfile;
import com.founder.userservice.exception.error.AccountAlreadyActivatedException;
import com.founder.userservice.exception.error.ActivationTokenException;
import com.founder.userservice.exception.error.UserAlreadyExistsException;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.EventMapper;
import com.founder.userservice.mapper.UserMapper;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.user.TokenRepository;
import com.founder.userservice.repository.user.UserProfileRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.security.JwtService;
import jakarta.mail.MessagingException;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;

import static com.founder.userservice.entity.user.TokenType.ACTIVATION;

@Service
@RequiredArgsConstructor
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

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Transactional(rollbackFor = MessagingException.class)
    public void register(RegistrationRequest request) throws MessagingException {
        if (userRepository.existsByEmail(request.email())) {
            throw new UserAlreadyExistsException("Email is already registered");
        }

        if (userRepository.existsByUserName(request.userName())) {
            throw new UserAlreadyExistsException("Username is already taken");
        }

        var userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("User role not found"));

        User user = userMapper.toUser(request);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRoles(List.of(userRole));
        user.setAccountLocked(false);
        user.setEnabled(false);

        userRepository.save(user);
        userProfileRepository.save(UserProfile.builder().user(user).build());
        generateAndSendToken(user, ACTIVATION);
        outboxHelper.saveOutbox(user.getId(), EventType.USER_CREATED, eventMapper.toUserCreatedEvent(user));
    }

    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        var auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email(),
                        request.password()
                )
        );

        var claims = new HashMap<String, Object>();
        var user = (User) auth.getPrincipal();
        claims.put("userId", user.getId());
        claims.put("fullname", user.fullName());

        var jwtToken = jwtService.generateToken(claims, user);
        var refreshToken = refreshTokenService.create(user);
        return new AuthenticationResponse(jwtToken, refreshToken.getToken());
    }

    @Transactional
    public AuthenticationResponse refreshToken(String refreshTokenStr) {
        var refreshToken = refreshTokenService.validateAndRotate(refreshTokenStr);
        var user = refreshToken.getUser();

        var claims = new HashMap<String, Object>();
        claims.put("userId", user.getId());
        claims.put("fullname", user.fullName());

        var jwtToken = jwtService.generateToken(claims, user);
        return new AuthenticationResponse(jwtToken, refreshToken.getToken());
    }

    public void logout(String refreshTokenStr) {
        refreshTokenService.revoke(refreshTokenStr);
    }

    @Transactional
    public void activate(String code, String email) {
        var token = validateToken(code, ACTIVATION, email);
        var user = token.getUser();

        user.setEnabled(true);
        userRepository.save(user);

        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);

        outboxHelper.saveOutbox(user.getId(), EventType.USER_UPDATED, eventMapper.toUserUpdatedEvent(user));
    }

    @Transactional(rollbackFor = MessagingException.class)
    public void resendActivation(String email) throws MessagingException {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (user.isEnabled()) {
            throw new AccountAlreadyActivatedException("Account is already activated");
        }

        generateAndSendToken(user, ACTIVATION);
    }

    private String generateAndSendToken(User user, TokenType type) throws MessagingException {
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
                .orElseThrow(() -> new ActivationTokenException("Invalid verification code"));

        if (!token.getUser().getEmail().equals(email)) {
            throw new ActivationTokenException("Invalid verification code");
        }

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new ActivationTokenException("Verification code has expired");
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
        throw new IllegalStateException("Failed to generate unique token after 10 attempts");
    }

    @Transactional(rollbackFor = MessagingException.class)
    public void forgotPassword(String email) throws MessagingException {
        var userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            return;
        }

        var user = userOpt.get();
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
                .orElseThrow(() -> new ActivationTokenException("Invalid password reset token"));

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new ActivationTokenException("Password reset token has expired");
        }

        var user = token.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);
        refreshTokenService.revokeAll(user.getId());
    }
}
