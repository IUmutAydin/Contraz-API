package com.founder.userservice.service.user;

import com.founder.userservice.dto.request.user.*;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.authentication.Token;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.authentication.TokenType;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.repository.authentication.TokenRepository;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.oauth.OAuthRevocationJobRepository;
import com.founder.userservice.service.authentication.RefreshTokenService;
import com.founder.userservice.service.email.EmailService;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserProfileRepository userProfileRepository;
    private final TokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final OutboxHelper outboxHelper;
    private final EventMapper eventMapper;
    private final EmailService emailService;
    private final RefreshTokenService refreshTokenService;
    private final OAuthRevocationJobRepository oauthRevocationJobRepository;
    private final MinimumAgePolicy minimumAgePolicy;

    @Transactional(readOnly = true)
    public UserResponse getUserInfo(Integer userId) {
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        return userMapper.toResponse(user);
    }

    public boolean isUsernameAvailable(String username) {
        return !userRepository.existsByUserName(username);
    }

    @Transactional
    public void banUser(Integer userId, Instant lockedUntil) {
        var user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        user.setAccountLocked(true);
        user.setAccountLockedUntil(lockedUntil);
        userRepository.save(user);
        refreshTokenService.revokeAll(userId);
    }

    @Transactional
    public void banUser(Integer userId, Long durationMs) {
        if (durationMs != null && durationMs <= 0) {
            throw new UserException(BusinessErrorCodes.INVALID_PARAMETER);
        }
        Instant lockedUntil = durationMs == null ? null : Instant.now().plusMillis(durationMs);
        banUser(userId, lockedUntil);
    }

    @Transactional
    public void unbanUser(Integer userId) {
        var user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        user.setAccountLocked(false);
        user.setAccountLockedUntil(null);
        userRepository.save(user);
    }

    @Transactional
    public void grantAdminRole(Integer userId) {
        var user = userRepository.findByIdAndAccountStatusAndEnabledTrueForUpdate(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        if (user.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getName()))) {
            return;
        }

        var adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow(() -> new UserException(BusinessErrorCodes.SERVER_ERROR));
        user.getRoles().removeIf(role -> "MODERATOR".equals(role.getName()));
        user.getRoles().add(adminRole);
        userRepository.save(user);
        refreshTokenService.revokeAll(userId);
    }

    @Transactional
    public void grantModeratorRole(Integer userId) {
        var user = userRepository.findByIdAndAccountStatusAndEnabledTrueForUpdate(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        if (user.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getName())
                || "MODERATOR".equals(role.getName()))) {
            return;
        }

        var moderatorRole = roleRepository.findByName("MODERATOR")
                .orElseThrow(() -> new UserException(BusinessErrorCodes.SERVER_ERROR));
        user.getRoles().add(moderatorRole);
        userRepository.save(user);
        refreshTokenService.revokeAll(userId);
    }

    @Transactional
    public void revokeModeratorRole(Integer userId) {
        var user = userRepository.findByIdAndAccountStatusAndEnabledTrueForUpdate(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        if (user.getRoles().removeIf(role -> "MODERATOR".equals(role.getName()))) {
            userRepository.save(user);
            refreshTokenService.revokeAll(userId);
        }
    }

    @Transactional(readOnly = true)
    public Page<UserSearchResponse> searchUsers(String query, Pageable pageable) {
        return userRepository.searchActiveUsers(query.trim(), AccountStatus.ACTIVE, pageable)
                .map(userMapper::toSearchResponse);
    }

    @Transactional(readOnly = true)
    public Page<UserSearchResponse> searchUsersForClubInvite(Integer clubId, Integer requesterId,
                                                             Integer creatorId, String query, Pageable pageable) {
        return userRepository.searchActiveUsersForClubInvite(
                        clubId, requesterId, creatorId, query.trim(), AccountStatus.ACTIVE,
                        ClubMembershipStatus.LEFT, pageable)
                .map(userMapper::toSearchResponse);
    }

    @Transactional
    public UserResponse updateUser(Integer userId, UserUpdateRequest request) {
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        minimumAgePolicy.requireAdult(request.birthDate());

        if (request.email() != null && !request.email().equals(user.getEmail())) {
            if (userRepository.existsByEmail(request.email())) {
                throw new UserException(BusinessErrorCodes.USER_ALREADY_EXISTS);
            }
        }

        if (request.userName() != null && !request.userName().equals(user.getUserNameField())) {
            if (userRepository.existsByUserName(request.userName())) {
                throw new UserException(BusinessErrorCodes.USER_ALREADY_EXISTS);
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
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));
        if (request.birthDate() != null) {
            minimumAgePolicy.requireAdult(request.birthDate());
        }

        if (request.userName() != null && !request.userName().equals(user.getUserNameField())) {
            if (userRepository.existsByUserName(request.userName())) {
                throw new UserException(BusinessErrorCodes.USER_ALREADY_EXISTS);
            }
        }

        userMapper.patchFromRequest(request, user);
        user = userRepository.save(user);
        outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_UPDATED,
                eventMapper.toUserUpdatedEvent(user));
        return userMapper.toResponse(user);
    }

    @Transactional
    public void deactivate(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        if (user.getAccountStatus() == AccountStatus.DEACTIVATED) {
            return;
        }

        user.setAccountStatus(AccountStatus.DEACTIVATED);
        userRepository.save(user);
        refreshTokenService.revokeAll(userId);
        outboxHelper.saveOutbox(String.valueOf(userId), "user", EventType.USER_DEACTIVATED,
                eventMapper.toUserDeactivatedEvent(userId));
    }

    @Transactional
    public void deletePermanently(Integer userId, String password) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        requirePasswordAuthentication(user);
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new AuthenticationException(BusinessErrorCodes.INCORRECT_PASSWORD);
        }

        deleteUserAndPublish(user);
    }

    @Transactional
    public void deletePermanentlyWithOAuth(Integer userId, OAuthRevocationJob revocationJob) {
        deletePermanentlyWithOAuth(userId, Optional.of(revocationJob));
    }

    @Transactional
    public void deletePermanentlyWithOAuth(Integer userId) {
        deletePermanentlyWithOAuth(userId, Optional.empty());
    }

    private void deletePermanentlyWithOAuth(Integer userId, Optional<OAuthRevocationJob> revocationJob) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        revocationJob.ifPresent(oauthRevocationJobRepository::save);
        deleteUserAndPublish(user);
    }

    @Transactional
    public void changeEmail(Integer userId, EmailChangeRequest request) {
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        requirePasswordAuthentication(user);
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new AuthenticationException(BusinessErrorCodes.INCORRECT_PASSWORD);
        }

        if (userRepository.existsByEmail(request.newEmail())) {
            throw new UserException(BusinessErrorCodes.USER_ALREADY_EXISTS);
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
                .orElseThrow(() -> new AuthenticationException(BusinessErrorCodes.VERIFICATION_TOKEN_INVALID));

        if (!token.getUser().getId().equals(userId)) {
            throw new AuthenticationException(BusinessErrorCodes.VERIFICATION_TOKEN_INVALID);
        }

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new AuthenticationException(BusinessErrorCodes.VERIFICATION_TOKEN_INVALID);
        }

        User user = token.getUser();
        if (!user.isActive()) {
            throw new AuthenticationException(BusinessErrorCodes.ACCOUNT_DISABLED);
        }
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
        User user = userRepository.findByIdAndAccountStatusAndEnabledTrue(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new UserException(BusinessErrorCodes.USER_NOT_FOUND));

        requirePasswordAuthentication(user);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new AuthenticationException(BusinessErrorCodes.INCORRECT_PASSWORD);
        }

        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new AuthenticationException(BusinessErrorCodes.PASSWORD_MISMATCH);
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
                .orElseThrow(() -> new AuthenticationException(BusinessErrorCodes.VERIFICATION_TOKEN_INVALID));

        if (!token.getUser().getId().equals(userId)) {
            throw new AuthenticationException(BusinessErrorCodes.VERIFICATION_TOKEN_INVALID);
        }

        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            token.setStatus(TokenStatus.EXPIRED);
            tokenRepository.save(token);
            throw new AuthenticationException(BusinessErrorCodes.VERIFICATION_TOKEN_INVALID);
        }

        User user = token.getUser();
        if (!user.isActive()) {
            throw new AuthenticationException(BusinessErrorCodes.ACCOUNT_DISABLED);
        }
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
        log.error("Failed to generate a unique verification token after 10 attempts");
        throw new UserException(BusinessErrorCodes.SERVER_ERROR);
    }

    private void requirePasswordAuthentication(User user) {
        if (user.getPassword() == null) {
            throw new AuthenticationException(BusinessErrorCodes.PASSWORD_AUTHENTICATION_REQUIRED);
        }
    }

    private void deleteUserAndPublish(User user) {
        Integer userId = user.getId();
        refreshTokenService.revokeAll(userId);
        userRepository.delete(user);
        outboxHelper.saveOutbox(String.valueOf(userId), "user", EventType.USER_DELETED,
                eventMapper.toUserDeletedEvent(userId));
    }
}
