package com.founder.fileservice.unit.service.file;

import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.service.S3Service;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class S3ServiceTest {

    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Presigner s3Presigner;

    @Test
    void generateDownloadUrl_baseUrlWithoutTrailingSlash_appendsEncodedObjectPath() {
        var service = serviceWithPublicUrl("https://cdn.example.com/assets");

        var result = service.generateDownloadUrl("clubs/7/banner image.png");

        assertThat(result).isEqualTo("https://cdn.example.com/assets/clubs/7/banner%20image.png");
    }

    @Test
    void generateDownloadUrl_baseUrlWithTrailingSlash_doesNotDuplicateSeparator() {
        var service = serviceWithPublicUrl("https://cdn.example.com/assets/");

        var result = service.generateDownloadUrl("users/42/profile.png");

        assertThat(result).isEqualTo("https://cdn.example.com/assets/users/42/profile.png");
    }

    @Test
    void generateDownloadUrl_withUpdatedAt_appendsCacheVersion() {
        var service = serviceWithPublicUrl("https://cdn.example.com/assets");

        var result = service.generateDownloadUrl(
                "users/42/profile-picture", Instant.parse("2026-08-31T10:30:00Z"));

        assertThat(result).isEqualTo("https://cdn.example.com/assets/users/42/profile-picture?v=2026-08-31T10:30:00Z");
    }

    @Test
    void generateDownloadUrl_withoutPublicUrl_throwsConfigurationError() {
        var service = serviceWithPublicUrl(" ");

        assertThatThrownBy(() -> service.generateDownloadUrl("users/42/profile.png"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("STORAGE_PROFILES_PUBLIC_URL must be configured for file downloads");
    }

    @Test
    void generatePresignedUploadUrl_buildsRequestForSharedBucket() throws Exception {
        var presignedRequest = org.mockito.Mockito.mock(PresignedPutObjectRequest.class);
        var expectedUrl = URI.create("http://localhost:9000/bucket/users/42/profile.png?signature=test")
                .toURL();
        when(presignedRequest.url()).thenReturn(expectedUrl);
        when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(presignedRequest);
        var service = serviceWithPublicUrl("https://cdn.example.com/assets");

        var result = service.generatePresignedUploadUrl("users/42/profile.png", "image/png", 2048L);

        assertThat(result).isEqualTo(expectedUrl.toString());
        var requestCaptor = ArgumentCaptor.forClass(PutObjectPresignRequest.class);
        verify(s3Presigner).presignPutObject(requestCaptor.capture());
        var putObjectRequest = requestCaptor.getValue().putObjectRequest();
        assertThat(putObjectRequest.bucket()).isEqualTo("debate-app-files");
        assertThat(putObjectRequest.key()).isEqualTo("users/42/profile.png");
        assertThat(putObjectRequest.contentType()).isEqualTo("image/png");
        assertThat(putObjectRequest.contentLength()).isEqualTo(2048L);
        assertThat(putObjectRequest.cacheControl()).isEqualTo(CACHE_CONTROL);
    }

    @Test
    void deleteFile_usesSharedBucketAndObjectKey() {
        var service = serviceWithPublicUrl("https://cdn.example.com/assets");

        service.deleteFile("clubs/7/banner.png");

        var requestCaptor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(requestCaptor.capture());
        assertThat(requestCaptor.getValue().bucket()).isEqualTo("debate-app-files");
        assertThat(requestCaptor.getValue().key()).isEqualTo("clubs/7/banner.png");
    }

    private S3Service serviceWithPublicUrl(String publicUrl) {
        var properties = new S3Properties(
                new S3Properties.Storage(
                        "http://localhost:9000", null, "access", "secret", "debate-app-files",
                        "us-east-1", true, false, publicUrl),
                new S3Properties.Upload(
                        5_000_000L, List.of("image/png"), new S3Properties.Presign(300, 900), CACHE_CONTROL),
                new S3Properties.Cleanup(10, 1_000L, 1_000L));
        return new S3Service(s3Client, s3Presigner, properties);
    }
}
