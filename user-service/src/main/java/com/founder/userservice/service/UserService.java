package com.founder.userservice.service;

import com.founder.userservice.dto.request.*;
import com.founder.userservice.dto.response.UserResponse;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.user.Token;
import com.founder.userservice.entity.user.TokenStatus;
import com.founder.userservice.entity.user.TokenType;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.ActivationTokenException;
import com.founder.userservice.exception.error.IncorrectPasswordException;
import com.founder.userservice.exception.error.PasswordMismatchException;
import com.founder.userservice.exception.error.UserAlreadyExistsException;
import com.founder.userservice.exception.error.UserNotFoundException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.EventMapper;
import com.founder.userservice.mapper.UserMapper;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.repository.user.TokenRepository;
import com.founder.userservice.repository.user.UserProfileRepository;
import org.springframework.transaction.annotation.Transactional;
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

    public UserResponse getUserInfo(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));
        return userMapper.toResponse(user);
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

        userMapper.updateFromRequest(request, user);
        user = userRepository.save(user);
        outboxHelper.saveOutbox(user.getId(), EventType.USER_UPDATED, eventMapper.toUserUpdatedEvent(user));
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse patchUser(Integer userId, UserPatchRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        userMapper.patchFromRequest(request, user);
        user = userRepository.save(user);
        outboxHelper.saveOutbox(user.getId(), EventType.USER_UPDATED, eventMapper.toUserUpdatedEvent(user));
        return userMapper.toResponse(user);
    }

    @Transactional
    public void delete(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        user.setDeleted(true);
        user.setEnabled(false);
        userRepository.save(user);
        outboxHelper.saveOutbox(userId, EventType.USER_SOFT_DELETED, eventMapper.toUserSoftDeletedEvent(userId));
    }

    @Transactional
    public void deletePermanently(Integer userId, String password) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IncorrectPasswordException("Current password is incorrect");
        }

        userRepository.delete(user);
        outboxHelper.saveOutbox(userId, EventType.USER_DELETED, eventMapper.toUserDeletedEvent(userId));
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

        String code = generateActivationCode(6);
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
    public void confirmEmailChange(EmailChangeConfirmRequest request) {
        Token token = tokenRepository.findByTokenAndTypeAndStatus(request.token(), TokenType.EMAIL_CHANGE, TokenStatus.PENDING)
                .orElseThrow(() -> new ActivationTokenException("Invalid email change token"));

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

        outboxHelper.saveOutbox(user.getId(), EventType.USER_UPDATED, eventMapper.toUserUpdatedEvent(user));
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

        String code = generateActivationCode(6);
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
    public void confirmPasswordChange(PasswordChangeConfirmRequest request) {
        Token token = tokenRepository.findByTokenAndTypeAndStatus(request.token(), TokenType.PASSWORD_RESET, TokenStatus.PENDING)
                .orElseThrow(() -> new ActivationTokenException("Invalid password change token"));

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

        outboxHelper.saveOutbox(user.getId(), EventType.USER_UPDATED, eventMapper.toUserUpdatedEvent(user));
    }

    private String generateActivationCode(int length) {
        var codeBuilder = new StringBuilder();
        var sr = new SecureRandom();
        for (int i = 0; i < length; i++) {
            codeBuilder.append(Integer.toString(sr.nextInt(0, 10)));
        }
        return codeBuilder.toString();
    }
}
