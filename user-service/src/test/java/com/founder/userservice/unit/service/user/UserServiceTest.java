package com.founder.userservice.unit.service.user;

import com.founder.userservice.dto.request.user.*;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.authentication.Token;
import com.founder.userservice.entity.authentication.TokenStatus;
import com.founder.userservice.entity.authentication.TokenType;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.event.user.UserDeletedEvent;
import com.founder.userservice.event.user.UserDeactivatedEvent;
import com.founder.userservice.event.user.UserUpdatedEvent;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.repository.authentication.TokenRepository;
import com.founder.userservice.repository.club.ClubRepository;
import com.founder.userservice.repository.moderation.ModerationContentActionRepository;
import com.founder.userservice.repository.moderation.ModerationReportRepository;
import com.founder.userservice.repository.moderation.ModerationUserActionRepository;
import com.founder.userservice.repository.oauth.OAuthRevocationJobRepository;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.service.authentication.RefreshTokenService;
import com.founder.userservice.service.email.EmailService;
import com.founder.userservice.service.user.UserService;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private ClubRepository clubRepository;
    @Mock
    private ModerationReportRepository moderationReportRepository;
    @Mock
    private ModerationContentActionRepository moderationContentActionRepository;
    @Mock
    private ModerationUserActionRepository moderationUserActionRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private TokenRepository tokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private UserMapper userMapper;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private EventMapper eventMapper;
    @Mock
    private EmailService emailService;
    @Mock
    private RefreshTokenService refreshTokenService;
    @Mock
    private OAuthRevocationJobRepository oauthRevocationJobRepository;
    @Mock
    private MinimumAgePolicy minimumAgePolicy;

    @InjectMocks
    private UserService userService;

    private User buildUser() {
        return User.builder()
                .id(1)
                .firstName("Test")
                .lastName("User")
                .email("test@example.com")
                .password("encodedPassword")
                .enabled(true)
                .accountStatus(AccountStatus.ACTIVE)
                .accountLocked(false)
                .roles(new ArrayList<>())
                .build();
    }

    @Test
    void grantAdminRole_replacesModeratorRole() {
        var user = buildUser();
        user.getRoles().add(Role.builder().name("MODERATOR").build());
        var adminRole = Role.builder().name("ADMIN").build();

        when(userRepository.findByIdAndAccountStatusAndEnabledTrueForUpdate(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(adminRole));

        userService.grantAdminRole(1);

        assertThat(user.getRoles()).extracting(Role::getName).containsExactly("ADMIN");
        verify(userRepository).save(user);
        verify(refreshTokenService).revokeAll(1);
    }

    @Test
    void grantModeratorRole_addsModeratorRole() {
        var user = buildUser();
        var moderatorRole = Role.builder().name("MODERATOR").build();

        when(userRepository.findByIdAndAccountStatusAndEnabledTrueForUpdate(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(roleRepository.findByName("MODERATOR")).thenReturn(Optional.of(moderatorRole));

        userService.grantModeratorRole(1);

        assertThat(user.getRoles()).extracting(Role::getName).containsExactly("MODERATOR");
        verify(userRepository).save(user);
        verify(refreshTokenService).revokeAll(1);
    }

    @Test
    void revokeModeratorRole_removesModeratorRole() {
        var user = buildUser();
        user.getRoles().add(Role.builder().name("MODERATOR").build());

        when(userRepository.findByIdAndAccountStatusAndEnabledTrueForUpdate(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));

        userService.revokeModeratorRole(1);

        assertThat(user.getRoles()).isEmpty();
        verify(userRepository).save(user);
        verify(refreshTokenService).revokeAll(1);
    }

    @Test
    void getUserInfo_found() {
        var user = buildUser();
        var response = UserResponse.builder()
                .id(1).firstName("Test").lastName("User")
                .email("test@example.com").enabled(true).build();

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userMapper.toResponse(user)).thenReturn(response);

        var result = userService.getUserInfo(1);

        assertThat(result).isEqualTo(response);
    }

    @Test
    void getUserInfo_notFound() {
        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(99, AccountStatus.ACTIVE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserInfo(99))
                .isInstanceOf(UserException.class)
                .hasMessage("User not found");
    }

    @Test
    void searchUsers_matchingUsers_returnsMappedPage() {
        var pageable = PageRequest.of(0, 20);
        var user = buildUser();
        var response = UserSearchResponse.builder()
                .userId(1)
                .userName("test")
                .firstName("Test")
                .lastName("User")
                .build();

        when(userRepository.searchActiveUsers("test", AccountStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(user), pageable, 1));
        when(userMapper.toSearchResponse(user)).thenReturn(response);

        var result = userService.searchUsers("  test  ", pageable);

        assertThat(result.getContent()).containsExactly(response);
        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(userRepository).searchActiveUsers("test", AccountStatus.ACTIVE, pageable);
    }

    @Test
    void updateUser_success() {
        var user = buildUser();
        var request = new UserUpdateRequest("NewFirst", "NewLast", "newuser", LocalDate.of(1995, 5, 15), null);
        var response = UserResponse.builder()
                .id(1).firstName("NewFirst").lastName("NewLast")
                .userName("newuser").email("test@example.com").build();

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);
        when(eventMapper.toUserUpdatedEvent(any(User.class))).thenReturn(new UserUpdatedEvent(1, "test@example.com", "NewFirst", "NewLast", "newuser", true));

        var result = userService.updateUser(1, request);

        assertThat(result).isEqualTo(response);
        verify(userMapper).updateFromRequest(request, user);
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_UPDATED), any());
    }

    @Test
    void updateUser_underageBirthDateIsRejectedBeforeUpdatingUser() {
        var user = buildUser();
        var birthDate = LocalDate.of(2008, 10, 11);
        var request = new UserUpdateRequest("New", "Name", "newname", birthDate, "new@example.com");
        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE))
                .thenReturn(Optional.of(user));
        doThrow(new LegalException(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET))
                .when(minimumAgePolicy).requireAdult(birthDate);

        assertThatThrownBy(() -> userService.updateUser(1, request))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET);

        verify(userRepository, never()).save(any());
        verify(userMapper, never()).updateFromRequest(any(), any());
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @Test
    void updateUser_emailConflict() {
        var user = buildUser();
        var request = new UserUpdateRequest(null, null, null, null, "other@example.com");

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail("other@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateUser(1, request))
                .isInstanceOf(UserException.class);
    }

    @Test
    void updateUser_userNameConflict() {
        var user = buildUser();
        var request = new UserUpdateRequest(null, null, "takenname", null, null);

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userRepository.existsByUserName("takenname")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateUser(1, request))
                .isInstanceOf(UserException.class)
                .hasMessage("User already exists");
    }

    @Test
    void updateUser_sameUserName_noConflict() {
        var user = buildUser();
        user.setUserName("myname");
        var request = new UserUpdateRequest(null, null, "myname", null, null);
        var response = UserResponse.builder()
                .id(1).firstName("Test").lastName("User")
                .userName("myname").email("test@example.com").build();

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);
        when(eventMapper.toUserUpdatedEvent(any(User.class))).thenReturn(new UserUpdatedEvent(1, "test@example.com", null, null, "myname", true));

        var result = userService.updateUser(1, request);

        assertThat(result).isEqualTo(response);
        verify(userRepository, never()).existsByUserName(anyString());
    }

    @Test
    void patchUser_success() {
        var user = buildUser();
        var request = new UserPatchRequest("Patched", null, null, null);
        var response = UserResponse.builder()
                .id(1).firstName("Patched").lastName("User")
                .email("test@example.com").build();

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toResponse(user)).thenReturn(response);
        when(eventMapper.toUserUpdatedEvent(any(User.class))).thenReturn(new UserUpdatedEvent(1, "test@example.com", "Patched", "User", null, true));

        var result = userService.patchUser(1, request);

        assertThat(result).isEqualTo(response);
        verify(userMapper).patchFromRequest(request, user);
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_UPDATED), any());
    }

    @Test
    void patchUser_underageBirthDateIsRejectedBeforeUpdatingUser() {
        var user = buildUser();
        var birthDate = LocalDate.of(2008, 10, 11);
        var request = new UserPatchRequest(null, null, null, birthDate);
        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE))
                .thenReturn(Optional.of(user));
        doThrow(new LegalException(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET))
                .when(minimumAgePolicy).requireAdult(birthDate);

        assertThatThrownBy(() -> userService.patchUser(1, request))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET);

        verify(userRepository, never()).save(any());
        verify(userMapper, never()).patchFromRequest(any(), any());
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @Test
    void patchUser_userNameConflict() {
        var user = buildUser();
        var request = new UserPatchRequest(null, null, "takenname", null);

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(userRepository.existsByUserName("takenname")).thenReturn(true);

        assertThatThrownBy(() -> userService.patchUser(1, request))
                .isInstanceOf(UserException.class)
                .hasMessage("User already exists");
    }

    @Test
    void deactivate_changesAccountStatusAndPublishesEvent() {
        var user = buildUser();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(eventMapper.toUserDeactivatedEvent(1)).thenReturn(new UserDeactivatedEvent(1));

        userService.deactivate(1);

        assertThat(user.getAccountStatus()).isEqualTo(AccountStatus.DEACTIVATED);
        verify(refreshTokenService).revokeAll(1);
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_DEACTIVATED), any());
    }

    @Test
    void deletePermanently_success() {
        var user = buildUser();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password123", "encodedPassword")).thenReturn(true);
        when(eventMapper.toUserDeletedEvent(1)).thenReturn(new UserDeletedEvent(1));

        userService.deletePermanently(1, "Password123");

        verify(userRepository).delete(user);
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_DELETED), any());
    }

    @Test
    void deletePermanentlyWithOAuth_withoutRevocationJob_deletesUserAndPublishesEvent() {
        var user = buildUser();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(eventMapper.toUserDeletedEvent(1)).thenReturn(new UserDeletedEvent(1));

        userService.deletePermanentlyWithOAuth(1);

        verify(userRepository).delete(user);
        verify(refreshTokenService).revokeAll(1);
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_DELETED), any());
        verify(oauthRevocationJobRepository, never()).save(any());
    }

    @Test
    void deletePermanently_wrongPassword() {
        var user = buildUser();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "encodedPassword")).thenReturn(false);

        assertThatThrownBy(() -> userService.deletePermanently(1, "wrong"))
                .isInstanceOf(AuthenticationException.class);

        verify(userRepository, never()).delete(any());
    }

    @Test
    void changeEmail_success() {
        var user = buildUser();
        var request = new EmailChangeRequest("new@example.com", "Password123");

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password123", "encodedPassword")).thenReturn(true);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(tokenRepository.save(any(Token.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.changeEmail(1, request);

        verify(tokenRepository).save(argThat(t ->
                t.getType() == TokenType.EMAIL_CHANGE &&
                t.getStatus() == TokenStatus.PENDING
        ));
        verify(emailService).sendEmailChangeEmail(eq("new@example.com"), anyString());
    }

    @Test
    void changeEmail_wrongPassword() {
        var user = buildUser();
        var request = new EmailChangeRequest("new@example.com", "wrong");

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "encodedPassword")).thenReturn(false);

        assertThatThrownBy(() -> userService.changeEmail(1, request))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void changeEmail_emailExists() {
        var user = buildUser();
        var request = new EmailChangeRequest("taken@example.com", "Password123");

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password123", "encodedPassword")).thenReturn(true);
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.changeEmail(1, request))
                .isInstanceOf(UserException.class);
    }

    @Test
    void confirmEmailChange_success() {
        var user = buildUser();
        var token = Token.builder()
                .id(1)
                .token("123456")
                .type(TokenType.EMAIL_CHANGE)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();

        when(tokenRepository.findByTokenAndTypeAndStatus("123456", TokenType.EMAIL_CHANGE, TokenStatus.PENDING))
                .thenReturn(Optional.of(token));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(eventMapper.toUserUpdatedEvent(any(User.class))).thenReturn(new UserUpdatedEvent(1, "new@example.com", null, null, null, true));

        userService.confirmEmailChange(1, new EmailChangeConfirmRequest("123456", "new@example.com"));

        assertThat(token.getStatus()).isEqualTo(TokenStatus.USED);
        assertThat(user.getEmail()).isEqualTo("new@example.com");
        verify(outboxHelper).saveOutbox(eq("1"), eq("user"),
                eq(com.founder.userservice.entity.outbox.EventType.USER_UPDATED), any());
    }

    @Test
    void confirmEmailChange_invalidToken() {
        when(tokenRepository.findByTokenAndTypeAndStatus("999999", TokenType.EMAIL_CHANGE, TokenStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.confirmEmailChange(1, new EmailChangeConfirmRequest("999999", "new@example.com")))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");
    }

    @Test
    void confirmEmailChange_expiredToken() {
        var user = buildUser();
        var token = Token.builder()
                .id(1)
                .token("123456")
                .type(TokenType.EMAIL_CHANGE)
                .status(TokenStatus.PENDING)
                .createdAt(LocalDateTime.now().minusMinutes(20))
                .expiresAt(LocalDateTime.now().minusMinutes(10))
                .user(user)
                .build();

        when(tokenRepository.findByTokenAndTypeAndStatus("123456", TokenType.EMAIL_CHANGE, TokenStatus.PENDING))
                .thenReturn(Optional.of(token));

        assertThatThrownBy(() -> userService.confirmEmailChange(1, new EmailChangeConfirmRequest("123456", "new@example.com")))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");

        assertThat(token.getStatus()).isEqualTo(TokenStatus.EXPIRED);
    }

    @Test
    void changePassword_success() {
        var user = buildUser();
        var request = new PasswordChangeRequest("Password123", "NewPassword456", "NewPassword456");

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password123", "encodedPassword")).thenReturn(true);
        when(tokenRepository.save(any(Token.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.changePassword(1, request);

        verify(tokenRepository).save(argThat(t ->
                t.getType() == TokenType.PASSWORD_RESET &&
                t.getStatus() == TokenStatus.PENDING
        ));
        verify(emailService).sendPasswordChangeEmail(eq("test@example.com"), anyString());
    }

    @Test
    void changePassword_wrongCurrentPassword() {
        var user = buildUser();
        var request = new PasswordChangeRequest("wrong", "NewPassword456", "NewPassword456");

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "encodedPassword")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(1, request))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void changePassword_mismatch() {
        var user = buildUser();
        var request = new PasswordChangeRequest("Password123", "NewPassword456", "DifferentPassword");

        when(userRepository.findByIdAndAccountStatusAndEnabledTrue(1, AccountStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password123", "encodedPassword")).thenReturn(true);

        assertThatThrownBy(() -> userService.changePassword(1, request))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void confirmPasswordChange_success() {
        var user = buildUser();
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
        when(passwordEncoder.encode("NewPassword456")).thenReturn("encodedNewPass");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        userService.confirmPasswordChange(1, new PasswordChangeConfirmRequest("123456", "NewPassword456"));

        assertThat(token.getStatus()).isEqualTo(TokenStatus.USED);
        assertThat(user.getPassword()).isEqualTo("encodedNewPass");
    }

    @Test
    void confirmPasswordChange_invalidToken() {
        when(tokenRepository.findByTokenAndTypeAndStatus("999999", TokenType.PASSWORD_RESET, TokenStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.confirmPasswordChange(1, new PasswordChangeConfirmRequest("999999", "NewPassword456")))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");
    }

    @Test
    void confirmPasswordChange_expiredToken() {
        var user = buildUser();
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

        assertThatThrownBy(() -> userService.confirmPasswordChange(1, new PasswordChangeConfirmRequest("123456", "NewPassword456")))
                .isInstanceOf(AuthenticationException.class)
                .hasMessage("Verification token is invalid");

        assertThat(token.getStatus()).isEqualTo(TokenStatus.EXPIRED);
    }

    @Test
    void isUsernameAvailable_available() {
        when(userRepository.existsByUserName("newname")).thenReturn(false);

        assertThat(userService.isUsernameAvailable("newname")).isTrue();
    }

    @Test
    void isUsernameAvailable_taken() {
        when(userRepository.existsByUserName("taken")).thenReturn(true);

        assertThat(userService.isUsernameAvailable("taken")).isFalse();
    }
}
