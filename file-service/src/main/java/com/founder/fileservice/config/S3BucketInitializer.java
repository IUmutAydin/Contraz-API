package com.founder.fileservice.config;

import com.founder.fileservice.properties.S3Properties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class S3BucketInitializer {

    private final S3Client s3Client;
    private final S3Properties s3Properties;

    @Bean
    public ApplicationRunner initializeS3Buckets() {
        return args -> {
            if (!s3Properties.storage().autoCreateBuckets()) {
                log.info("Auto bucket creation disabled — buckets must exist: '{}', '{}'",
                        s3Properties.storage().debateBucket(), s3Properties.storage().profilesBucket());
                return;
            }
            ensureBucketExists(s3Properties.storage().debateBucket());
            ensureBucketExists(s3Properties.storage().profilesBucket());
        };
    }

    private void ensureBucketExists(String bucket) {
        try {
            s3Client.headBucket(HeadBucketRequest.builder()
                    .bucket(bucket)
                    .build());
            log.info("Bucket '{}' already exists", bucket);
        } catch (NoSuchBucketException e) {
            log.info("Bucket '{}' not found, creating...", bucket);
            s3Client.createBucket(CreateBucketRequest.builder()
                    .bucket(bucket)
                    .build());
            log.info("Bucket '{}' created successfully", bucket);
        } catch (SdkException e) {
            log.error("Failed to verify/create bucket '{}': {}", bucket, e.getMessage(), e);
            throw e;
        }
    }
}
