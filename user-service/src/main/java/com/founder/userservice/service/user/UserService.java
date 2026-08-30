package com.founder.userservice.service.user;

import com.founder.userservice.dto.request.user.*;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.authentication.Token;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.authentication.TokenType;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.authentication.ActivationTokenException;
import com.founder.userservice.exception.error.authentication.IncorrectPasswordException;
import com.founder.userservice.exception.error.authentication.PasswordMismatchException;
import com.founder.userservice.exception.error.user.UserAlreadyExistsException;
import com.founder.userservice.exception.error.user.UserNotFoundException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.repository.authentication.TokenRepository;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.service.email.EmailService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final TokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final OutboxHelper outboxHelper;
    private final EventMapper eventMapper;
    private final EmailService emailService;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public UserResponse getUserInfo(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));
        return userMapper.toResponse(user);
    }

    public boolean isUsernameAvailable(String username) {
        return !userRepository.existsByUserName(username);
    }

    @Transactional(readOnly = true)
    public Page<UserSearchResponse> searchUsers(String query, Pageable pageable) {
        return userRepository.searchActiveUsers(query.trim(), pageable)
                .map(userMapper::toSearchResponse);
    }

    @Transactional
    public UserResponse updateUser(Integer userId, UserUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        if (request.email() != null && !request.email().equals(user.getEmail())) {
            if (userRepository.existsByEmail(request.email())) {
                throw new UserAlreadyExistsException("Email already registered: " + request.email());
            }
        }

        if (request.userName() != null && !request.userName().equals(user.getUserNameField())) {
            if (userRepository.existsByUserName(request.userName())) {
                throw new UserAlreadyExistsException("Username is already taken: " + request.userName());
            }
        }

        userMapper.updateFromRequest(request, user);
        user = userRepository.save(user);
        outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse patchUser(Integer userId, UserPatchRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        if (request.userName() != null && !request.userName().equals(user.getUserNameField())) {
            if (userRepository.existsByUserName(request.userName())) {
                throw new UserAlreadyExistsException("Username is already taken: " + request.userName());
            }
        }

        userMapper.patchFromRequest(request, user);
        user = userRepository.save(user);
        outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));
        return userMapper.toResponse(user);
    }

    @Transactional
    public void delete(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        user.setDeleted(true);
        user.setEnabled(false);
        userRepository.save(user);
        outboxHelper.saveOutbox(String.valueOf(userId), "user", EventType.USER_SOFT_DELETED,
                eventMapper.toUserSoftDeletedEvent(userId));
    }

    @Transactional
    public void deletePermanently(Integer userId, String password) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IncorrectPasswordException("Current password is incorrect");
        }

        userRepository.delete(user);
        outboxHelper.saveOutbox(String.valueOf(userId), "user", EventType.USER_DELETED,
                eventMapper.toUserDeletedEvent(userId));
    }

    @Transactional
    public void changeEmail(Integer userId, EmailChangeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new IncorrectPasswordException("Current password is incorrect");
        }

        if (userRepository.existsByEmail(request.newEmail())) {
            throw new UserAlreadyExistsException("Email already registered: " + request.newEmail());
        }

        tokenRepository.findByUserIdAndTypeAndStatus(userId, TokenType.EMAIL_CHANGE, TokenStatus.PENDING)
                .forEach(t -> {
                    t.setStatus(TokenStatus.REVOKED);
                    tokenRepository.save(t);
                });

        String code = generateUniqueCode(TokenType.EMAIL_CHANGE);
        Token token = Token.builder()
                .token(code)
                .type(TokenType.EMAIL_CHANGE)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();
        tokenRepository.save(token);

        emailService.sendEmailChangeEmail(request.newEmail(), code);
    }

    @Transactional
    public void confirmEmailChange(Integer userId, EmailChangeConfirmRequest request) {
        Token token = tokenRepository.findByTokenAndTypeAndStatus(request.token(), TokenType.EMAIL_CHANGE, TokenStatus.PENDING)
                .orElseThrow(() -> new ActivationTokenException("Invalid email change token"));

        if (!token.getUser().getId().equals(userId)) {
            throw new ActivationTokenException("Invalid email change token");
        }

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new ActivationTokenException("Email change token has expired");
        }

        User user = token.getUser();
        user.setEmail(request.newEmail());
        userRepository.save(user);
        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);

        outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));
    }

    @Transactional
    public void changePassword(Integer userId, PasswordChangeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new IncorrectPasswordException("Current password is incorrect");
        }

        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new PasswordMismatchException("New password and confirmation do not match");
        }

        tokenRepository.findByUserIdAndTypeAndStatus(userId, TokenType.PASSWORD_RESET, TokenStatus.PENDING)
                .forEach(t -> {
                    t.setStatus(TokenStatus.REVOKED);
                    tokenRepository.save(t);
                });

        String code = generateUniqueCode(TokenType.PASSWORD_RESET);
        Token token = Token.builder()
                .token(code)
                .type(TokenType.PASSWORD_RESET)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();
        tokenRepository.save(token);

        emailService.sendPasswordChangeEmail(user.getEmail(), code);
    }

    @Transactional
    public void confirmPasswordChange(Integer userId, PasswordChangeConfirmRequest request) {
        Token token = tokenRepository.findByTokenAndTypeAndStatus(request.token(), TokenType.PASSWORD_RESET, TokenStatus.PENDING)
                .orElseThrow(() -> new ActivationTokenException("Invalid password change token"));

        if (!token.getUser().getId().equals(userId)) {
            throw new ActivationTokenException("Invalid password change token");
        }

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new ActivationTokenException("Password change token has expired");
        }

        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        token.setStatus(TokenStatus.USED);
        token.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(token);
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
}
