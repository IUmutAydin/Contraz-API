package com.founder.fileservice.config;

import com.founder.fileservice.properties.S3Properties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(S3Properties.class)
public class S3Config {

    private final S3Properties s3Properties;

    
    @Bean
    public S3Client s3Client() {
        var storage = s3Properties.storage();

        return S3Client.builder()
                .endpointOverride(URI.create(storage.endpoint()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(storage.accessKey(), storage.secretKey())
                ))
                .region(Region.of(storage.region()))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(storage.pathStyleAccess())
                        .build())
                .build();
    }

    
    @Bean
    public S3Presigner s3Presigner() {
        var storage = s3Properties.storage();
        String presignUrl = storage.presignEndpoint() != null && !storage.presignEndpoint().isBlank()
                ? storage.presignEndpoint() : storage.endpoint();

        return S3Presigner.builder()
                .endpointOverride(URI.create(presignUrl))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(storage.accessKey(), storage.secretKey())
                ))
                .region(Region.of(storage.region()))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(storage.pathStyleAccess())
                        .build())
                .build();
    }
}
