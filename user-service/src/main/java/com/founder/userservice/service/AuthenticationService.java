package com.founder.userservice.service;

import com.founder.userservice.dto.request.AuthenticationRequest;
import com.founder.userservice.dto.request.RegistrationRequest;
import com.founder.userservice.dto.response.AuthenticationResponse;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.user.Token;
import com.founder.userservice.entity.user.TokenStatus;
import com.founder.userservice.entity.user.TokenType;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.AccountAlreadyActivatedException;
import com.founder.userservice.exception.error.ActivationTokenException;
import com.founder.userservice.exception.error.UserAlreadyExistsException;
import com.founder.userservice.kafka.UserEventProducer;
import com.founder.userservice.mapper.UserMapper;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.user.TokenRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.security.JwtService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final UserMapper userMapper;
    private final UserEventProducer userEventProducer;

    @Transactional
    public AuthenticationResponse register(RegistrationRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new UserAlreadyExistsException("Email already registered: " + request.email());
        }

        Role userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("Default role USER not found"));

        User user = User.builder()
                .firstName(request.firstName())
                .lastName(request.lastName())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .roles(List.of(userRole))
                .accountLocked(false)
                .enabled(false)
                .build();

        user = userRepository.save(user);

        String activationToken = UUID.randomUUID().toString();
        Token token = Token.builder()
                .token(activationToken)
                .type(TokenType.ACTIVATION)
                .status(TokenStatus.PENDING)
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(86400))
                .user(user)
                .build();
        tokenRepository.save(token);

        emailService.sendActivationEmail(user.getEmail(), activationToken);
        userEventProducer.publishUserCreated(user);

        return AuthenticationResponse.builder()
                .token(jwtService.generateToken(user))
                .userId(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .build();
    }

    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        var user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BadCredentialsException("Invalid credentials");
        }

        return AuthenticationResponse.builder()
                .token(jwtService.generateToken(user))
                .userId(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .build();
    }

    @Transactional
    public void activateAccount(String token) {
        Token activationToken = tokenRepository.findByTokenAndTypeAndStatus(token, TokenType.ACTIVATION, TokenStatus.PENDING)
                .orElseThrow(() -> new ActivationTokenException("Invalid activation token"));

        if (activationToken.getExpiresAt().isBefore(Instant.now())) {
            activationToken.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(activationToken);
            throw new ActivationTokenException("Activation token has expired");
        }

        User user = activationToken.getUser();
        if (user.isEnabled()) {
            throw new AccountAlreadyActivatedException("Account is already activated");
        }

        user.setEnabled(true);
        userRepository.save(user);

        activationToken.setStatus(TokenStatus.USED);
        activationToken.setValidatedAt(Instant.now());
        tokenRepository.save(activationToken);
    }

    @Transactional
    public void resendActivation(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            if (user.isEnabled()) {
                return;
            }

            var pendingTokens = tokenRepository.findByUserIdAndTypeAndStatus(
                    user.getId(), TokenType.ACTIVATION, TokenStatus.PENDING);
            pendingTokens.forEach(t -> t.setStatus(TokenStatus.EXPIRED));
            tokenRepository.saveAll(pendingTokens);

            String activationToken = UUID.randomUUID().toString();
            Token token = Token.builder()
                    .token(activationToken)
                    .type(TokenType.ACTIVATION)
                    .status(TokenStatus.PENDING)
                    .createdAt(Instant.now())
                    .expiresAt(Instant.now().plusSeconds(86400))
                    .user(user)
                    .build();
            tokenRepository.save(token);

            emailService.sendActivationEmail(user.getEmail(), activationToken);
        });
    }
}
