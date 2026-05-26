package com.founder.fileservice.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "file")
public record S3Properties(

        Storage storage,

        Upload upload
) {

    
    public record Storage(
            String endpoint,
            String accessKey,
            String secretKey,
            String bucket,
            String profilesBucket,
            String region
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
}
