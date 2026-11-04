package com.founder.userservice.service.oauth;

import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.event.EventMapper;
import com.founder.userservice.mapper.oauth.OAuthIdentityMapper;
import com.founder.userservice.mapper.oauth.OAuthUserMapper;
import com.founder.userservice.repository.oauth.OAuthIdentityRepository;
import com.founder.userservice.repository.profile.UserProfileRepository;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.authentication.AuthenticationService;
import com.founder.userservice.service.legal.LegalAcceptanceService;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuthAccountService {

    private final OAuthIdentityRepository oauthIdentityRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final RoleRepository roleRepository;
    private final OAuthIdentityMapper identityMapper;
    private final OAuthUserMapper userMapper;
    private final AuthenticationService authenticationService;
    private final OutboxHelper outboxHelper;
    private final EventMapper eventMapper;
    private final MinimumAgePolicy minimumAgePolicy;
    private final LegalAcceptanceService legalAcceptanceService;

    @Transactional
    public AuthenticationResponse authenticate(VerifiedOAuthIdentity identity) {
        validateEmailClaim(identity, false);
        var oauthIdentity = oauthIdentityRepository.findByProviderAndSubject(identity.provider(), identity.subject())
                .orElse(null);
        if (oauthIdentity != null) {
            return authenticationService.authenticateOAuth(oauthIdentity.getUser());
        }

        validateEmailClaim(identity, true);
        var existingUser = userRepository.findByEmail(identity.email()).orElse(null);
        if (existingUser == null) {
            throw new AuthenticationException(ACCOUNT_PENDING_ONBOARDING);
        }
        var linkedUser = linkRotatedSubject(identity, existingUser);
        if (linkedUser.isPresent()) {
            return authenticationService.authenticateOAuth(linkedUser.get());
        }
        throw new AuthenticationException(AUTH_METHOD_CONFLICT);
    }

    @Transactional
    public AuthenticationResponse completeOnboarding(VerifiedOAuthIdentity identity,
                                                       OAuthOnboardingRequest request) {
        var acceptedDocuments = legalAcceptanceService.validateRegistrationAcceptance(request.legalAcceptance());
        validateEmailClaim(identity, true);
        var existingIdentity = oauthIdentityRepository.findByProviderAndSubject(identity.provider(), identity.subject())
                .orElse(null);
        if (existingIdentity != null) {
            var response = authenticationService.authenticateOAuth(existingIdentity.getUser());
            legalAcceptanceService.recordAcceptedDocuments(existingIdentity.getUser(), acceptedDocuments);
            return response;
        }

        minimumAgePolicy.requireAdult(request.birthDate());
        var existingUser = userRepository.findByEmail(identity.email()).orElse(null);
        if (existingUser != null) {
            var linkedUser = linkRotatedSubject(identity, existingUser);
            if (linkedUser.isPresent()) {
                var response = authenticationService.authenticateOAuth(linkedUser.get());
                legalAcceptanceService.recordAcceptedDocuments(linkedUser.get(), acceptedDocuments);
                return response;
            }
            throw new AuthenticationException(AUTH_METHOD_CONFLICT);
        }
        if (userRepository.existsByUserName(request.userName())) {
            throw new UserException(USER_ALREADY_EXISTS);
        }

        var userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> {
                    log.error("Required USER role is not configured");
                    return new UserException(USER_ROLE_NOT_CONFIGURED);
                });
        var user = userMapper.toActiveUser(request, identity.email());
        user.setRoles(List.of(userRole));
        user = userRepository.save(user);

        var profile = userProfileRepository.save(UserProfile.builder().user(user).build());
        user.setProfile(profile);
        oauthIdentityRepository.save(identityMapper.toIdentity(identity, user));
        legalAcceptanceService.recordAcceptedDocuments(user, acceptedDocuments);
        outboxHelper.saveOutbox(String.valueOf(user.getId()), "user", EventType.USER_CREATED,
                eventMapper.toUserCreatedEvent(user));

        return authenticationService.authenticateOAuth(user);
    }

    private void validateEmailClaim(VerifiedOAuthIdentity identity, boolean required) {
        if (identity.provider() == OAuthProvider.GOOGLE && !identity.emailVerified()) {
            throw new AuthenticationException(PROVIDER_EMAIL_UNVERIFIED);
        }
        if (identity.email() != null && !identity.email().isBlank() && !identity.emailVerified()) {
            throw new AuthenticationException(PROVIDER_EMAIL_UNVERIFIED);
        }
        if (required && (identity.email() == null || identity.email().isBlank())) {
            throw new AuthenticationException(PROVIDER_EMAIL_REQUIRED);
        }
    }

    private enum LinkRejection {
        PASSWORD_ACCOUNT,
        NO_SAME_PROVIDER_IDENTITY
    }

    private Optional<User> linkRotatedSubject(VerifiedOAuthIdentity identity, User user) {
        if (user.getPassword() != null) {
            log.warn("OAuth subject rotation link rejected [provider={}, maskedEmail={}, outcome={}]",
                    identity.provider(), maskEmail(identity.email()), LinkRejection.PASSWORD_ACCOUNT);
            return Optional.empty();
        }
        if (!oauthIdentityRepository.existsByUser_IdAndProvider(user.getId(), identity.provider())) {
            log.warn("OAuth subject rotation link rejected [provider={}, maskedEmail={}, outcome={}]",
                    identity.provider(), maskEmail(identity.email()), LinkRejection.NO_SAME_PROVIDER_IDENTITY);
            return Optional.empty();
        }
        oauthIdentityRepository.save(identityMapper.toIdentity(identity, user));
        log.info("OAuth identity linked after subject rotation [provider={}, userId={}]",
                identity.provider(), user.getId());
        return Optional.of(user);
    }

    private String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "unknown";
        }
        var atIndex = email.indexOf('@');
        if (atIndex <= 1) {
            return "***" + (atIndex >= 0 ? email.substring(atIndex) : "");
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }
}
