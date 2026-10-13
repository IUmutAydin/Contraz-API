package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.repository.oauth.OAuthRevocationJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OAuthRevocationJobService {

    private final OAuthRevocationJobRepository jobRepository;

    @Value("${app.oauth.revocation.lease-seconds:120}")
    private long leaseSeconds;

    @Value("${app.oauth.revocation.max-attempts:5}")
    private int maxAttempts;

    @Transactional
    public List<OAuthRevocationJob> claimReadyJobs(int batchSize) {
        var now = Instant.now();
        var jobs = jobRepository.findReadyForLease(now, batchSize);
        var leaseUntil = now.plusSeconds(leaseSeconds);
        jobs.forEach(job -> job.setLeaseUntil(leaseUntil));
        return jobRepository.saveAll(jobs);
    }

    @Transactional
    public void discardExpired() {
        jobRepository.deleteExpired(Instant.now());
    }

    @Transactional
    public void complete(Integer jobId) {
        jobRepository.deleteById(jobId);
    }

    @Transactional
    public void retryOrDiscard(Integer jobId) {
        jobRepository.findById(jobId).ifPresent(job -> {
            var now = Instant.now();
            var attempts = job.getAttemptCount() + 1;
            if (attempts >= maxAttempts || !job.getExpiresAt().isAfter(now)) {
                jobRepository.delete(job);
                return;
            }
            job.setAttemptCount(attempts);
            job.setLeaseUntil(null);
            job.setNextAttemptAt(now.plusSeconds(backoffSeconds(attempts)));
            jobRepository.save(job);
        });
    }

    @Transactional
    public void discard(Integer jobId) {
        jobRepository.deleteById(jobId);
    }

    private long backoffSeconds(int attempts) {
        return Math.min(30L * (1L << Math.min(attempts - 1, 6)), 1800L);
    }
}
