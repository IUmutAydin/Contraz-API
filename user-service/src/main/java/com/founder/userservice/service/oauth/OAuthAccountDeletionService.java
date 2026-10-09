package com.founder.userservice.service.oauth;

import com.founder.userservice.dto.request.user.DeleteAccountRequest;
import com.founder.userservice.dto.request.user.OAuthDeletionProof;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.entity.oauth.OAuthRevocationTokenType;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.repository.oauth.OAuthIdentityRepository;
import com.founder.userservice.service.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_DELETION_IDENTITY_MISMATCH;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_DELETION_PROOF_REQUIRED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID;

@Service
@RequiredArgsConstructor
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
        userService.deletePermanentlyWithOAuth(userId, prepareRevocationJob(userId, request.oauthProof()));
    }

    private OAuthRevocationJob prepareRevocationJob(Integer userId, OAuthDeletionProof proof) {
        var credential = new OAuthTokenCredential(
                proof.provider(), proof.identityToken(), proof.rawNonce(), proof.authorizationCode());
        var verifiedIdentity = authenticationService.verify(credential);
        oauthIdentityRepository.findByProviderAndSubjectAndUser_Id(
                        verifiedIdentity.provider(), verifiedIdentity.subject(), userId)
                .orElseThrow(() -> new AuthenticationException(OAUTH_DELETION_IDENTITY_MISMATCH));

        var client = providerTokenClients.stream()
                .filter(candidate -> candidate.provider() == proof.provider())
                .findFirst()
                .orElseThrow(() -> new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID));
        var exchange = client.exchangeAuthorizationCode(proof.authorizationCode());
        var exchangedIdentity = authenticationService.verify(new OAuthTokenCredential(
                proof.provider(), exchange.identityToken(), proof.rawNonce(), null));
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
        return OAuthRevocationJob.builder()
                .provider(proof.provider())
                .tokenCiphertext(revocationCipher.encrypt(token))
                .tokenType(tokenType)
                .nextAttemptAt(now)
                .expiresAt(now.plusSeconds(86400))
                .build();
    }
}
