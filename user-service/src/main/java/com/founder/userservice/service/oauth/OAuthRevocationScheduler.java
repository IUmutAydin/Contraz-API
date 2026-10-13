package com.founder.userservice.service.oauth;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.oauth.OAuthProviderUnavailableException;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OAuthRevocationScheduler {

    private final OAuthRevocationJobService jobService;
    private final OAuthRevocationCipher revocationCipher;
    private final List<OAuthProviderTokenClient> providerTokenClients;

    @Value("${app.oauth.revocation.batch-size:20}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${app.oauth.revocation.retry-interval-ms:60000}")
    public void revokeReadyTokens() {
        jobService.discardExpired();
        jobService.claimReadyJobs(batchSize).forEach(this::revoke);
    }

    private void revoke(OAuthRevocationJob job) {
        try {
            var client = providerTokenClients.stream()
                    .filter(candidate -> candidate.provider() == job.getProvider())
                    .findFirst()
                    .orElseThrow(() -> new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID));
            var token = revocationCipher.decrypt(job.getTokenCiphertext());
            client.revoke(token, job.getTokenType().name().toLowerCase());
            jobService.complete(job.getId());
        } catch (RestClientResponseException exception) {
            var status = exception.getStatusCode();
            if (status.value() == 408 || status.value() == 429 || status.is5xxServerError()) {
                jobService.retryOrDiscard(job.getId());
                return;
            }
            jobService.discard(job.getId());
        } catch (RestClientException | OAuthProviderUnavailableException exception) {
            jobService.retryOrDiscard(job.getId());
        } catch (BaseException exception) {
            log.error("Discarding OAuth revocation job id={} due to terminal processing failure", job.getId());
            jobService.discard(job.getId());
        }
    }
}
