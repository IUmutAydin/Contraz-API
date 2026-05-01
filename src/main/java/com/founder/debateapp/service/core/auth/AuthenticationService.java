package com.founder.debateapp.service.core.auth;

import com.founder.debateapp.dto.request.auth.AuthenticationRequest;
import com.founder.debateapp.dto.request.auth.RegistrationRequest;
import com.founder.debateapp.dto.request.user.EmailChangeConfirmRequest;
import com.founder.debateapp.dto.request.user.EmailChangeRequest;
import com.founder.debateapp.dto.request.user.PasswordChangeConfirmRequest;
import com.founder.debateapp.dto.request.user.PasswordChangeRequest;
import com.founder.debateapp.dto.response.auth.AuthenticationResponse;
import com.founder.debateapp.dto.response.user.UserResponse;
import com.founder.debateapp.entity.user.Token;
import com.founder.debateapp.entity.user.TokenStatus;
import com.founder.debateapp.entity.user.TokenType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.entity.user.UserProfile;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.user.AccountAlreadyActivatedException;
import com.founder.debateapp.exception.error.user.ActivationTokenException;
import com.founder.debateapp.exception.error.user.IncorrectPasswordException;
import com.founder.debateapp.exception.error.user.PasswordMismatchException;
import com.founder.debateapp.exception.error.user.UserAlreadyExistsException;
import com.founder.debateapp.exception.error.user.UserNotFoundException;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.mapper.UserMapper;
import com.founder.debateapp.repository.role.RoleRepository;
import com.founder.debateapp.repository.user.TokenRepository;
import com.founder.debateapp.repository.user.UserProfileRepository;
import com.founder.debateapp.repository.user.UserRepository;
import com.founder.debateapp.security.JwtService;
import com.founder.debateapp.service.core.email.EmailService;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import static com.founder.debateapp.entity.user.TokenType.*;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final UserMapper userMapper;
    private final EventMapper eventMapper;
    private final PasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final EmailService emailService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwt;
    private final OutboxHelper outboxHelper;
    private final UserProfileRepository userProfileRepository;
    
    @Transactional(rollbackFor = MessagingException.class)
    public void register(RegistrationRequest request) throws MessagingException {
        if (userRepository.findByEmail(request.email()).isPresent()) {
            throw new UserAlreadyExistsException("Email is already registered");
        }

        if (userRepository.findByUserName(request.userName()).isPresent()) {
            throw new UserAlreadyExistsException("Username is already taken");
        }

        var userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("User role not found"));

        User user = userMapper.toUser(request);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setEnabled(false);
        user.setAccountLocked(false);
        user.setRoles(List.of(userRole));

        userRepository.save(user);

        userProfileRepository.save(UserProfile.builder().user(user).build());

        generateAndSendToken(user, ACTIVATE_ACCOUNT);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_CREATED,
                eventMapper.toUserCreatedEvent(user));
    }

    @Transactional
    public void activate(String code) {
        var token = validateToken(code, ACTIVATE_ACCOUNT);

        var user = token.getUser();
        user.setEnabled(true);
        userRepository.save(user);

        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));
    }

    @Transactional(rollbackFor = MessagingException.class)
    public void resendActivation(String email) throws MessagingException {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (user.isEnabled()) {
            throw new AccountAlreadyActivatedException("Account is already activated");
        }

        generateAndSendToken(user, ACTIVATE_ACCOUNT);
    }

    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        var auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email(),
                        request.password()
                )
        );

        var claims = new HashMap<String, Object>();
        var user = ((User) auth.getPrincipal());

        claims.put("fullname", user.fullName());
        var jwtToken = jwt.generateToken(claims, user);

        return new AuthenticationResponse(jwtToken);
    }

    @Transactional(rollbackFor = MessagingException.class)
    public void requestEmailChange(Integer userId, EmailChangeRequest request) throws MessagingException {
        var user = findUserById(userId);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new IncorrectPasswordException("Current password is incorrect");
        }
        
        generateAndSendToken(user, EMAIL_CHANGE);
    }

    @Transactional
    public UserResponse confirmEmailChange(Integer userId, EmailChangeConfirmRequest request) {
        var token = validateToken(request.code(), EMAIL_CHANGE);

        if (!token.getUser().getId().equals(userId)) {
            throw new ActivationTokenException("Verification code does not belong to this user");
        }

        if (userRepository.findByEmail(request.newEmail()).isPresent()) {
            throw new UserAlreadyExistsException("Email is already in use");
        }

        var user = token.getUser();
        user.setEmail(request.newEmail());
        userRepository.save(user);

        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));

        return userMapper.toResponse(user);
    }

    @Transactional(rollbackFor = MessagingException.class)
    public void requestPasswordChange(Integer userId, PasswordChangeRequest request) throws MessagingException {
        var user = findUserById(userId);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new IncorrectPasswordException("Current password is incorrect");
        }

        generateAndSendToken(user, PASSWORD_CHANGE);
    }

    @Transactional
    public void confirmPasswordChange(Integer userId, PasswordChangeConfirmRequest request) {
        var token = validateToken(request.code(), PASSWORD_CHANGE);
        
        if (passwordEncoder.matches(request.newPassword(), token.getUser().getPassword())) {
            throw new PasswordMismatchException("New password cannot be the same as the current password");
        }

        if (!token.getUser().getId().equals(userId)) {
            throw new ActivationTokenException("Verification code does not belong to this user");
        }

        var user = token.getUser();
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);

        outboxHelper.publishAndSave(AggregateType.USER, user.getId(), EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));
    }

    private String generateAndSendToken(User user, TokenType type) throws MessagingException {
        revokeExistingToken(user.getId());
        
        String code = generateActivationCode(6);
        var token = Token.builder()
                .token(code)
                .type(type)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();
        tokenRepository.save(token);


        emailService.sendEmail(user.getEmail(), user.getFirstName(), type.getEmailTemplate(), code);
        return code;
    }

    private Token validateToken(String code, TokenType expectedType) {
        var token = tokenRepository.findByTokenAndTypeAndStatus(code, expectedType, TokenStatus.PENDING)
                .orElseThrow(() -> new ActivationTokenException("Invalid verification code"));

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new ActivationTokenException("Verification code has expired");
        }

        return token;
    }

    private void revokeExistingToken(Integer userId) {
        tokenRepository.findByUserIdAndStatus(userId, TokenStatus.PENDING)
                .ifPresent(t -> {
                    t.setStatus(TokenStatus.REVOKED);
                    tokenRepository.save(t);
                });
    }

    private String generateActivationCode(int length) {
        StringBuilder codeBuilder = new StringBuilder();
        var sr = new SecureRandom();

        for (int i = 0; i < length; i++) {
            codeBuilder.append(Integer.toString(sr.nextInt(0, 10)));
        }

        return codeBuilder.toString();
    }

    private User findUserById(Integer id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
    }
}
