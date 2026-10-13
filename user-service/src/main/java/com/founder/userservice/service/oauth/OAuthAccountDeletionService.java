package com.founder.userservice.service.oauth;

import com.founder.userservice.dto.request.user.DeleteAccountRequest;
import com.founder.userservice.dto.request.user.OAuthDeletionProof;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.entity.oauth.OAuthRevocationTokenType;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.oauth.OAuthProviderUnavailableException;
import com.founder.userservice.repository.oauth.OAuthIdentityRepository;
import com.founder.userservice.service.user.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_DELETION_IDENTITY_MISMATCH;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_DELETION_PROOF_REQUIRED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuthAccountDeletionService {

    private final UserService userService;
    private final OAuthAuthenticationService authenticationService;
    private final OAuthIdentityRepository oauthIdentityRepository;
    private final List<OAuthProviderTokenClient> providerTokenClients;
    private final OAuthRevocationCipher revocationCipher;

    public void deletePermanently(Integer userId, DeleteAccountRequest request) {
        if (request.password() != null && !request.password().isBlank()) {
            userService.deletePermanently(userId, request.password());
            return;
        }
        if (request.oauthProof() == null) {
            throw new AuthenticationException(OAUTH_DELETION_PROOF_REQUIRED);
        }
        var revocationJob = prepareRevocationJob(userId, request.oauthProof());
        revocationJob.ifPresentOrElse(
                job -> userService.deletePermanentlyWithOAuth(userId, job),
                () -> userService.deletePermanentlyWithOAuth(userId));
        log.info("OAuth account deletion completed for provider={} userId={} tokenRevocationQueued={}",
                request.oauthProof().provider(), userId, revocationJob.isPresent());
    }

    private Optional<OAuthRevocationJob> prepareRevocationJob(Integer userId, OAuthDeletionProof proof) {
        var credential = new OAuthTokenCredential(
                proof.provider(), proof.identityToken(), proof.rawNonce(), proof.authorizationCode());
        var verifiedIdentity = verifyDeletionIdentity(
                credential, "submitted_proof", authenticationService::verify);
        oauthIdentityRepository.findByProviderAndSubjectAndUser_Id(
                        verifiedIdentity.provider(), verifiedIdentity.subject(), userId)
                .orElseThrow(() -> new AuthenticationException(OAUTH_DELETION_IDENTITY_MISMATCH));

        var client = providerTokenClients.stream()
                .filter(candidate -> candidate.provider() == proof.provider())
                .findFirst()
                .orElseThrow(() -> new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID));
        OAuthTokenExchangeResult exchange;
        try {
            exchange = client.exchangeAuthorizationCode(proof.authorizationCode());
        } catch (AuthenticationException exception) {
            log.warn("OAuth account deletion authorization code exchange failed for provider={}", proof.provider());
            throw exception;
        } catch (OAuthProviderUnavailableException exception) {
            log.warn("OAuth account deletion will proceed without token revocation because provider exchange is unavailable for provider={}",
                    proof.provider());
            return Optional.empty();
        }
        var exchangedIdentity = verifyDeletionIdentity(new OAuthTokenCredential(
                proof.provider(), exchange.identityToken(), null, null),
                "exchanged_token", authenticationService::verifyExchangedToken);
        if (!verifiedIdentity.subject().equals(exchangedIdentity.subject())) {
            throw new AuthenticationException(OAUTH_DELETION_IDENTITY_MISMATCH);
        }

        var tokenType = exchange.refreshToken() == null || exchange.refreshToken().isBlank()
                ? OAuthRevocationTokenType.ACCESS_TOKEN
                : OAuthRevocationTokenType.REFRESH_TOKEN;
        var token = tokenType == OAuthRevocationTokenType.REFRESH_TOKEN
                ? exchange.refreshToken()
                : exchange.accessToken();
        if (token == null || token.isBlank()) {
            throw new AuthenticationException(OAUTH_DELETION_PROOF_REQUIRED);
        }
        var now = Instant.now();
        return Optional.of(OAuthRevocationJob.builder()
                .provider(proof.provider())
                .tokenCiphertext(revocationCipher.encrypt(token))
                .tokenType(tokenType)
                .nextAttemptAt(now)
                .expiresAt(now.plusSeconds(86400))
                .build());
    }

    private VerifiedOAuthIdentity verifyDeletionIdentity(
            OAuthTokenCredential credential,
            String tokenStage,
            Function<OAuthTokenCredential, VerifiedOAuthIdentity> verifier) {
        try {
            return verifier.apply(credential);
        } catch (AuthenticationException exception) {
            log.warn("OAuth account deletion identity validation failed for provider={} tokenStage={}",
                    credential.provider(), tokenStage);
            throw exception;
        }
    }
}
