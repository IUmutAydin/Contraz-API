package com.founder.fileservice.service;

import com.founder.fileservice.properties.S3Properties;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3Service {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final S3Properties s3Properties;
    private String bucketName;
    private String profilesBucketName;

    @PostConstruct
    void init() {
        this.bucketName = s3Properties.storage().debateBucket();
        this.profilesBucketName = s3Properties.storage().profilesBucket();
        if (s3Properties.storage().autoCreateBuckets()) {
            ensureBucketExists(bucketName);
            ensureBucketExists(profilesBucketName);
        } else {
            log.info("Auto bucket creation disabled — buckets must exist: '{}', '{}'", bucketName, profilesBucketName);
        }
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

    public void deleteFile(String objectKey) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey)
                .build());
        log.info("Deleted object '{}' from bucket '{}'", objectKey, bucketName);
    }

    public void deleteProfilesFile(String objectKey) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(profilesBucketName)
                .key(objectKey)
                .build());
        log.info("Deleted object '{}' from bucket '{}'", objectKey, profilesBucketName);
    }

    public String generatePresignedDownloadUrl(String objectKey) {
        var expirySeconds = s3Properties.upload().presign().downloadExpirySeconds();
        PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofSeconds(expirySeconds))
                        .getObjectRequest(GetObjectRequest.builder()
                                .bucket(bucketName)
                                .key(objectKey)
                                .build())
                        .build());
        log.info("Generated presigned download URL for '{}' (expires in {}s)", objectKey, expirySeconds);
        return presignedRequest.url().toString();
    }

    public String generateProfilesPresignedDownloadUrl(String objectKey) {
        var expirySeconds = s3Properties.upload().presign().downloadExpirySeconds();
        PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofSeconds(expirySeconds))
                        .getObjectRequest(GetObjectRequest.builder()
                                .bucket(profilesBucketName)
                                .key(objectKey)
                                .build())
                        .build());
        log.info("Generated presigned download URL for '{}' (expires in {}s)", objectKey, expirySeconds);
        return presignedRequest.url().toString();
    }

    public String generatePresignedUploadUrl(String objectKey, String contentType, long contentLength) {
        var expirySeconds = s3Properties.upload().presign().uploadExpirySeconds();
        var presignedRequest = s3Presigner.presignPutObject(
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofSeconds(expirySeconds))
                        .putObjectRequest(PutObjectRequest.builder()
                                .bucket(bucketName)
                                .key(objectKey)
                                .contentType(contentType)
                                .contentLength(contentLength)
                                .build())
                        .build());
        log.info("Generated presigned upload URL for '{}' (expires in {}s)", objectKey, expirySeconds);
        return presignedRequest.url().toString();
    }

    public String generateProfilesPresignedUploadUrl(String objectKey, String contentType, long contentLength) {
        var expirySeconds = s3Properties.upload().presign().uploadExpirySeconds();
        var presignedRequest = s3Presigner.presignPutObject(
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofSeconds(expirySeconds))
                        .putObjectRequest(PutObjectRequest.builder()
                                .bucket(profilesBucketName)
                                .key(objectKey)
                                .contentType(contentType)
                                .contentLength(contentLength)
                                .build())
                        .build());
        log.info("Generated presigned upload URL for '{}' (expires in {}s)", objectKey, expirySeconds);
        return presignedRequest.url().toString();
    }

    public HeadObjectResponse headObject(String objectKey) {
        return s3Client.headObject(HeadObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey)
                .build());
    }

    public HeadObjectResponse headProfilesObject(String objectKey) {
        return s3Client.headObject(HeadObjectRequest.builder()
                .bucket(profilesBucketName)
                .key(objectKey)
                .build());
    }
}
