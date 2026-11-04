package com.founder.userservice.unit.service.oauth;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.entity.oauth.OAuthIdentity;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.oauth.OAuthIdentityMapper;
import com.founder.userservice.mapper.oauth.OAuthUserMapper;
import com.founder.userservice.repository.oauth.OAuthIdentityRepository;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.authentication.AuthenticationService;
import com.founder.userservice.service.oauth.OAuthAccountService;
import com.founder.userservice.service.oauth.VerifiedOAuthIdentity;
import com.founder.userservice.service.legal.LegalAcceptanceService;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthAccountServiceTest {

    private static final VerifiedOAuthIdentity GOOGLE_IDENTITY = new VerifiedOAuthIdentity(
            OAuthProvider.GOOGLE, "google-subject", "person@example.com", true);

    @Mock
    private OAuthIdentityRepository oauthIdentityRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private OAuthIdentityMapper identityMapper;
    @Mock
    private OAuthUserMapper userMapper;
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private OutboxHelper outboxHelper;
    @Mock
    private EventMapper eventMapper;
    @Mock
    private MinimumAgePolicy minimumAgePolicy;
    @Mock
    private LegalAcceptanceService legalAcceptanceService;

    @InjectMocks
    private OAuthAccountService accountService;

    private AuthenticationResponse response;

    @BeforeEach
    void setUp() {
        response = new AuthenticationResponse("access-token", "refresh-token", List.of("USER"));
    }

    @Test
    void authenticate_linkedIdentityUsesExistingAuthenticationFlow() {
        var user = activeUser(31);
        var linkedIdentity = OAuthIdentity.builder().user(user).provider(OAuthProvider.GOOGLE).subject("google-subject").build();
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.of(linkedIdentity));
        when(authenticationService.authenticateOAuth(user)).thenReturn(response);

        var result = accountService.authenticate(GOOGLE_IDENTITY);

        assertThat(result).isEqualTo(response);
        verify(authenticationService).authenticateOAuth(user);
        verify(userRepository, never()).findByEmail(any());
    }

    @Test
    void authenticate_unknownIdentityRequiresOnboarding() {
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.empty());

        assertAuthenticationError(() -> accountService.authenticate(GOOGLE_IDENTITY),
                BusinessErrorCodes.ACCOUNT_PENDING_ONBOARDING);
    }

    @Test
    void authenticate_existingEmailWithDifferentMethodRejectsAutomaticLinking() {
        var existingUser = passwordUser(33);
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));

        assertAuthenticationError(() -> accountService.authenticate(GOOGLE_IDENTITY),
                BusinessErrorCodes.AUTH_METHOD_CONFLICT);
        verify(oauthIdentityRepository, never()).existsByUser_IdAndProvider(any(), any());
        verify(oauthIdentityRepository, never()).save(any());
        verify(authenticationService, never()).authenticateOAuth(any());
    }

    @Test
    void authenticate_rotatedSameProviderSubjectLinksPasswordlessAccount() {
        var existingUser = activeUser(34);
        var rotatedIdentity = OAuthIdentity.builder().user(existingUser).provider(OAuthProvider.GOOGLE)
                .subject("google-subject").build();
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));
        when(oauthIdentityRepository.existsByUser_IdAndProvider(34, OAuthProvider.GOOGLE)).thenReturn(true);
        when(identityMapper.toIdentity(GOOGLE_IDENTITY, existingUser)).thenReturn(rotatedIdentity);
        when(authenticationService.authenticateOAuth(existingUser)).thenReturn(response);

        var result = accountService.authenticate(GOOGLE_IDENTITY);

        assertThat(result).isEqualTo(response);
        verify(oauthIdentityRepository).save(rotatedIdentity);
        verify(authenticationService).authenticateOAuth(existingUser);
        verify(userRepository, never()).save(any());
    }

    @Test
    void authenticate_rotatedSubjectWithoutSameProviderIdentityConflicts() {
        var existingUser = activeUser(35);
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));
        when(oauthIdentityRepository.existsByUser_IdAndProvider(35, OAuthProvider.GOOGLE)).thenReturn(false);

        assertAuthenticationError(() -> accountService.authenticate(GOOGLE_IDENTITY),
                BusinessErrorCodes.AUTH_METHOD_CONFLICT);
        verify(oauthIdentityRepository, never()).save(any());
        verify(authenticationService, never()).authenticateOAuth(any());
    }

    @Test
    void authenticate_rotatedSubjectPasswordAccountStillConflicts() {
        var existingUser = passwordUser(36);
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));

        assertAuthenticationError(() -> accountService.authenticate(GOOGLE_IDENTITY),
                BusinessErrorCodes.AUTH_METHOD_CONFLICT);
        verify(oauthIdentityRepository, never()).existsByUser_IdAndProvider(any(), any());
        verify(oauthIdentityRepository, never()).save(any());
        verify(authenticationService, never()).authenticateOAuth(any());
    }

    @Test
    void authenticate_conflictLogsMaskedEmail() {
        var existingUser = passwordUser(37);
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));

        assertRotationRejectionLogged(() -> accountService.authenticate(GOOGLE_IDENTITY), "PASSWORD_ACCOUNT");

        verify(oauthIdentityRepository, never()).existsByUser_IdAndProvider(any(), any());
        verify(oauthIdentityRepository, never()).save(any());
        verify(authenticationService, never()).authenticateOAuth(any());
    }

    @Test
    void authenticate_conflictWithoutSameProviderIdentityLogsOutcome() {
        var existingUser = activeUser(40);
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));
        when(oauthIdentityRepository.existsByUser_IdAndProvider(40, OAuthProvider.GOOGLE)).thenReturn(false);

        assertRotationRejectionLogged(() -> accountService.authenticate(GOOGLE_IDENTITY),
                "NO_SAME_PROVIDER_IDENTITY");

        verify(oauthIdentityRepository, never()).save(any());
        verify(authenticationService, never()).authenticateOAuth(any());
    }

    @Test
    void authenticate_unverifiedGoogleEmailIsRejectedEvenForLinkedIdentity() {
        var identity = new VerifiedOAuthIdentity(OAuthProvider.GOOGLE, "google-subject", "person@example.com", false);

        assertAuthenticationError(() -> accountService.authenticate(identity),
                BusinessErrorCodes.PROVIDER_EMAIL_UNVERIFIED);
        verify(oauthIdentityRepository, never()).findByProviderAndSubject(any(), any());
    }

    @Test
    void authenticate_unverifiedAppleEmailIsRejected() {
        var identity = new VerifiedOAuthIdentity(OAuthProvider.APPLE, "apple-subject", "person@example.com", false);

        assertAuthenticationError(() -> accountService.authenticate(identity),
                BusinessErrorCodes.PROVIDER_EMAIL_UNVERIFIED);
    }

    @Test
    void authenticate_linkedAppleIdentityCanSignInWithoutProviderEmail() {
        var user = activeUser(32);
        var identity = new VerifiedOAuthIdentity(OAuthProvider.APPLE, "apple-subject", null, false);
        var linked = OAuthIdentity.builder().user(user).provider(OAuthProvider.APPLE).subject("apple-subject").build();
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.APPLE, "apple-subject"))
                .thenReturn(Optional.of(linked));
        when(authenticationService.authenticateOAuth(user)).thenReturn(response);

        assertThat(accountService.authenticate(identity)).isEqualTo(response);
    }

    @Test
    void authenticate_unknownAppleIdentityWithoutEmailRequiresOnboardingEmail() {
        var identity = new VerifiedOAuthIdentity(OAuthProvider.APPLE, "apple-subject", null, false);
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.APPLE, "apple-subject"))
                .thenReturn(Optional.empty());

        assertAuthenticationError(() -> accountService.authenticate(identity), BusinessErrorCodes.PROVIDER_EMAIL_REQUIRED);
    }

    @Test
    void completeOnboarding_createsActiveUserProfileIdentityEventAndSession() {
        var request = onboardingRequest();
        var role = Role.builder().id(1).name("USER").build();
        var user = activeUser(44);
        var profile = UserProfile.builder().user(user).build();
        var oauthIdentity = OAuthIdentity.builder().user(user).provider(OAuthProvider.GOOGLE)
                .subject("google-subject").build();
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.empty());
        when(userRepository.existsByUserName("person_44")).thenReturn(false);
        when(roleRepository.findByName("USER")).thenReturn(Optional.of(role));
        when(userMapper.toActiveUser(request, "person@example.com")).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        when(userProfileRepository.save(any(UserProfile.class))).thenReturn(profile);
        when(identityMapper.toIdentity(GOOGLE_IDENTITY, user)).thenReturn(oauthIdentity);
        when(authenticationService.authenticateOAuth(user)).thenReturn(response);

        var result = accountService.completeOnboarding(GOOGLE_IDENTITY, request);

        assertThat(result).isEqualTo(response);
        assertThat(user.getRoles()).containsExactly(role);
        assertThat(user.getProfile()).isSameAs(profile);
        verify(userRepository).save(user);
        verify(userProfileRepository).save(any(UserProfile.class));
        verify(oauthIdentityRepository).save(oauthIdentity);
        verify(outboxHelper).saveOutbox(eq("44"), eq("user"), eq(EventType.USER_CREATED), any());
        verify(authenticationService).authenticateOAuth(user);
    }

    @Test
    void completeOnboarding_existingIdentityAuthenticatesWithoutCreatingDuplicateAccount() {
        var request = onboardingRequest();
        var user = activeUser(45);
        var linked = OAuthIdentity.builder().user(user).provider(OAuthProvider.GOOGLE)
                .subject("google-subject").build();
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.of(linked));
        when(authenticationService.authenticateOAuth(user)).thenReturn(response);

        assertThat(accountService.completeOnboarding(GOOGLE_IDENTITY, request)).isEqualTo(response);

        verify(userRepository, never()).save(any());
        verify(userProfileRepository, never()).save(any());
        verify(oauthIdentityRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @Test
    void completeOnboarding_missingEmailRejectsBeforeCreatingRecords() {
        var identity = new VerifiedOAuthIdentity(OAuthProvider.APPLE, "apple-subject", null, false);

        assertAuthenticationError(() -> accountService.completeOnboarding(identity, onboardingRequest()),
                BusinessErrorCodes.PROVIDER_EMAIL_REQUIRED);
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeOnboarding_emailAlreadyUsedByAnotherAuthMethodRejectsLinking() {
        var existingUser = passwordUser(38);
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));
        lenient().when(oauthIdentityRepository.existsByUser_IdAndProvider(38, OAuthProvider.GOOGLE)).thenReturn(false);

        assertAuthenticationError(() -> accountService.completeOnboarding(GOOGLE_IDENTITY, onboardingRequest()),
                BusinessErrorCodes.AUTH_METHOD_CONFLICT);
        verify(oauthIdentityRepository, never()).existsByUser_IdAndProvider(any(), any());
        verify(roleRepository, never()).findByName(any());
        verify(userRepository, never()).save(any());
        verify(userProfileRepository, never()).save(any());
        verify(oauthIdentityRepository, never()).save(any());
    }

    @Test
    void completeOnboarding_rotatedSameProviderSubjectLinksPasswordlessAccount() {
        var request = onboardingRequest();
        var existingUser = activeUser(39);
        var rotatedIdentity = OAuthIdentity.builder().user(existingUser).provider(OAuthProvider.GOOGLE)
                .subject("google-subject").build();
        when(legalAcceptanceService.validateRegistrationAcceptance(request.legalAcceptance())).thenReturn(List.of());
        when(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, "google-subject"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(existingUser));
        when(oauthIdentityRepository.existsByUser_IdAndProvider(39, OAuthProvider.GOOGLE)).thenReturn(true);
        when(identityMapper.toIdentity(GOOGLE_IDENTITY, existingUser)).thenReturn(rotatedIdentity);
        when(authenticationService.authenticateOAuth(existingUser)).thenReturn(response);

        var result = accountService.completeOnboarding(GOOGLE_IDENTITY, request);

        assertThat(result).isEqualTo(response);
        verify(oauthIdentityRepository).save(rotatedIdentity);
        verify(authenticationService).authenticateOAuth(existingUser);
        verify(legalAcceptanceService).recordAcceptedDocuments(existingUser, List.of());
        verify(userRepository, never()).save(any());
        verify(userProfileRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
    }

    @Test
    void completeOnboarding_usernameAlreadyUsedRejectsCreation() {
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.empty());
        when(userRepository.existsByUserName("person_44")).thenReturn(true);

        assertThatThrownBy(() -> accountService.completeOnboarding(GOOGLE_IDENTITY, onboardingRequest()))
                .isInstanceOf(UserException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.USER_ALREADY_EXISTS);
        verify(roleRepository, never()).findByName(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeOnboarding_missingUserRoleFailsWithoutPersistingUser() {
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.empty());
        when(userRepository.existsByUserName("person_44")).thenReturn(false);
        when(roleRepository.findByName("USER")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.completeOnboarding(GOOGLE_IDENTITY, onboardingRequest()))
                .isInstanceOf(UserException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.USER_ROLE_NOT_CONFIGURED);
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeOnboarding_underageUserIsRejectedBeforeAccountWrites() {
        var request = new OAuthOnboardingRequest(
                OAuthProvider.GOOGLE, "identity-token", "nonce-at-least-16-chars", null,
                "Person", "Example", "person_44", LocalDate.of(2008, 10, 11));
        doThrow(new LegalException(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET))
                .when(minimumAgePolicy).requireAdult(request.birthDate());

        assertThatThrownBy(() -> accountService.completeOnboarding(GOOGLE_IDENTITY, request))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET);

        verify(userRepository, never()).save(any());
        verify(userProfileRepository, never()).save(any());
        verify(oauthIdentityRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(any(), any(), any(), any());
        verify(authenticationService, never()).authenticateOAuth(any());
    }

    private OAuthOnboardingRequest onboardingRequest() {
        return new OAuthOnboardingRequest(OAuthProvider.GOOGLE, "identity-token", "nonce-at-least-16-chars",
                null, "Person", "Example", "person_44", LocalDate.of(1995, 5, 15));
    }

    private User activeUser(Integer userId) {
        return User.builder()
                .id(userId)
                .firstName("Person")
                .lastName("Example")
                .email("person@example.com")
                .accountStatus(AccountStatus.ACTIVE)
                .enabled(true)
                .accountLocked(false)
                .roles(List.of())
                .build();
    }

    private User passwordUser(Integer userId) {
        var user = activeUser(userId);
        user.setPassword("encoded-password");
        return user;
    }

    private void assertRotationRejectionLogged(org.assertj.core.api.ThrowableAssert.ThrowingCallable action,
                                               String expectedOutcome) {
        var logger = (Logger) LoggerFactory.getLogger(OAuthAccountService.class);
        var appender = new ListAppender<ILoggingEvent>();
        appender.start();
        var previousLevel = logger.getLevel();
        logger.setLevel(Level.WARN);
        logger.addAppender(appender);
        try {
            assertAuthenticationError(action, BusinessErrorCodes.AUTH_METHOD_CONFLICT);
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
        }

        var messages = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
        assertThat(messages).anySatisfy(message -> assertThat(message)
                .contains("maskedEmail=")
                .contains("***")
                .contains("outcome=" + expectedOutcome));
        assertThat(messages).allSatisfy(message -> assertThat(message).doesNotContain("person@example.com"));
    }

    private void assertAuthenticationError(org.assertj.core.api.ThrowableAssert.ThrowingCallable action,
                                           BusinessErrorCodes errorCode) {
        assertThatThrownBy(action)
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}
