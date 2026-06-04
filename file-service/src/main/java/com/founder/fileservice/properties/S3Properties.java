package com.founder.fileservice.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "file")
public record S3Properties(

        Storage storage,

        Upload upload,

        Cleanup cleanup
) {

    
    public record Storage(
            String endpoint,
            String presignEndpoint,
            String accessKey,
            String secretKey,
            String debateBucket,
            String profilesBucket,
            String region,
            boolean pathStyleAccess,
            boolean autoCreateBuckets,
            String profilesPublicUrl
    ) {}

    
    public record Upload(
            Long maxFileSizeBytes,
            List<String> allowedMimeTypes,
            Presign presign
    ) {}

    
    public record Presign(
            int uploadExpirySeconds,
            int downloadExpirySeconds
    ) {}

    
    public record Cleanup(
            int batchSize,
            long pendingIntervalMs,
            long failedIntervalMs
    ) {}
}
