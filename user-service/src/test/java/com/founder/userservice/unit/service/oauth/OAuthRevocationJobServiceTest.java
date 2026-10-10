package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.entity.oauth.OAuthRevocationTokenType;
import com.founder.userservice.repository.oauth.OAuthRevocationJobRepository;
import com.founder.userservice.service.oauth.OAuthRevocationJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthRevocationJobServiceTest {

    @Mock
    private OAuthRevocationJobRepository jobRepository;

    private OAuthRevocationJobService jobService;

    @BeforeEach
    void setUp() {
        jobService = new OAuthRevocationJobService(jobRepository);
        ReflectionTestUtils.setField(jobService, "leaseSeconds", 30L);
        ReflectionTestUtils.setField(jobService, "maxAttempts", 5);
    }

    @Test
    void claimReadyJobs_leasesEverySelectedJobAndPersistsLease() {
        var job = job(1, 0, Instant.now().plusSeconds(3600));
        when(jobRepository.findReadyForLease(any(Instant.class), org.mockito.ArgumentMatchers.eq(10)))
                .thenReturn(new ArrayList<>(List.of(job)));
        when(jobRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        var claimed = jobService.claimReadyJobs(10);

        assertThat(claimed).containsExactly(job);
        assertThat(job.getLeaseUntil()).isAfter(Instant.now());
        assertThat(job.getLeaseUntil()).isBeforeOrEqualTo(Instant.now().plusSeconds(30));
        verify(jobRepository).saveAll(anyList());
    }

    @Test
    void retryOrDiscard_firstFailureSchedulesThirtySecondRetryAndReleasesLease() {
        var job = job(2, 0, Instant.now().plusSeconds(3600));
        job.setLeaseUntil(Instant.now().plusSeconds(30));
        when(jobRepository.findById(2)).thenReturn(Optional.of(job));
        when(jobRepository.save(job)).thenReturn(job);

        var before = Instant.now();
        jobService.retryOrDiscard(2);

        assertThat(job.getAttemptCount()).isEqualTo(1);
        assertThat(job.getLeaseUntil()).isNull();
        assertThat(job.getNextAttemptAt()).isBetween(before.plusSeconds(30), before.plusSeconds(31));
        verify(jobRepository).save(job);
        verify(jobRepository, never()).delete(job);
    }

    @Test
    void retryOrDiscard_laterFailureUsesExponentialBackoff() {
        var job = job(3, 2, Instant.now().plusSeconds(3600));
        when(jobRepository.findById(3)).thenReturn(Optional.of(job));
        when(jobRepository.save(job)).thenReturn(job);

        var before = Instant.now();
        jobService.retryOrDiscard(3);

        assertThat(job.getAttemptCount()).isEqualTo(3);
        assertThat(job.getNextAttemptAt()).isBetween(before.plusSeconds(120), before.plusSeconds(121));
    }

    @Test
    void retryOrDiscard_maxAttemptsDeletesJobWithoutSavingRetry() {
        var job = job(4, 4, Instant.now().plusSeconds(3600));
        when(jobRepository.findById(4)).thenReturn(Optional.of(job));

        jobService.retryOrDiscard(4);

        verify(jobRepository).delete(job);
        verify(jobRepository, never()).save(job);
    }

    @Test
    void retryOrDiscard_expiredJobDeletesItEvenBeforeAttemptLimit() {
        var job = job(5, 0, Instant.now().minusSeconds(1));
        when(jobRepository.findById(5)).thenReturn(Optional.of(job));

        jobService.retryOrDiscard(5);

        verify(jobRepository).delete(job);
        verify(jobRepository, never()).save(job);
    }

    @Test
    void retryOrDiscard_capsBackoffAtThirtyMinutes() {
        ReflectionTestUtils.setField(jobService, "maxAttempts", 100);
        var job = job(6, 6, Instant.now().plusSeconds(3600));
        when(jobRepository.findById(6)).thenReturn(Optional.of(job));
        when(jobRepository.save(job)).thenReturn(job);

        var before = Instant.now();
        jobService.retryOrDiscard(6);

        assertThat(job.getNextAttemptAt()).isBetween(before.plusSeconds(1800), before.plusSeconds(1801));
    }

    @Test
    void claimReadyJobs_withNoReadyJobsDoesNotPersistAnyLease() {
        when(jobRepository.findReadyForLease(any(Instant.class), org.mockito.ArgumentMatchers.eq(5)))
                .thenReturn(List.of());

        assertThat(jobService.claimReadyJobs(5)).isEmpty();

        verify(jobRepository).saveAll(anyList());
    }

    @Test
    void discardExpiredAndCompleteDelegateToRepository() {
        jobService.discardExpired();
        jobService.complete(7);
        jobService.discard(8);

        verify(jobRepository).deleteExpired(any(Instant.class));
        verify(jobRepository).deleteById(7);
        verify(jobRepository).deleteById(8);
    }

    private OAuthRevocationJob job(Integer id, int attempts, Instant expiresAt) {
        return OAuthRevocationJob.builder()
                .id(id)
                .provider(OAuthProvider.GOOGLE)
                .tokenCiphertext("encrypted-token")
                .tokenType(OAuthRevocationTokenType.REFRESH_TOKEN)
                .attemptCount(attempts)
                .nextAttemptAt(Instant.now())
                .expiresAt(expiresAt)
                .build();
    }
}
