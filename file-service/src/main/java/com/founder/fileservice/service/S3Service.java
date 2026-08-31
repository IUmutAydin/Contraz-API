package com.founder.fileservice.service;

import com.founder.fileservice.properties.S3Properties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3Service {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final S3Properties s3Properties;

    public void deleteFile(String objectKey) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(s3Properties.storage().profilesBucket())
                .key(objectKey)
                .build());
        log.info("Deleted object '{}' from bucket '{}'", objectKey, s3Properties.storage().profilesBucket());
    }

    public String generateDownloadUrl(String objectKey) {
        return generateDownloadUrl(objectKey, null);
    }

    public String generateDownloadUrl(String objectKey, Instant updatedAt) {
        String publicUrl = s3Properties.storage().profilesPublicUrl();
        if (publicUrl == null || publicUrl.isBlank()) {
            throw new IllegalStateException("STORAGE_PROFILES_PUBLIC_URL must be configured for file downloads");
        }
        var builder = UriComponentsBuilder.fromUriString(publicUrl)
                .pathSegment(objectKey.split("/"));
        if (updatedAt != null) {
            builder.queryParam("v", updatedAt);
        }
        String url = builder.build().encode().toUriString();
        log.info("Generated public CDN URL for '{}'", objectKey);
        return url;
    }

    public String generatePresignedUploadUrl(String objectKey, String contentType, long contentLength) {
        var expirySeconds = s3Properties.upload().presign().uploadExpirySeconds();
        var cacheControl = s3Properties.upload().cacheControl();
        var presignedRequest = s3Presigner.presignPutObject(
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofSeconds(expirySeconds))
                        .putObjectRequest(PutObjectRequest.builder()
                                .bucket(s3Properties.storage().profilesBucket())
                                .key(objectKey)
                                .contentType(contentType)
                                .contentLength(contentLength)
                                .cacheControl(cacheControl)
                                .build())
                        .build());
        log.info("Generated presigned upload URL for '{}' (expires in {}s)", objectKey, expirySeconds);
        return presignedRequest.url().toString();
    }

    public HeadObjectResponse headObject(String objectKey) {
        return s3Client.headObject(HeadObjectRequest.builder()
                .bucket(s3Properties.storage().profilesBucket())
                .key(objectKey)
                .build());
    }

}
