package com.founder.fileservice.unit.mapper;

import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.mapper.ProfilePictureMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.lang.reflect.Field;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ProfilePictureMapperTest {

    private static ProfilePictureMapper profilePictureMapper;

    @BeforeAll
    static void setUp() {
        profilePictureMapper = Mappers.getMapper(ProfilePictureMapper.class);
    }

    private ProfilePictureMetadata buildMetadata() {
        return ProfilePictureMetadata.builder()
                .id(1)
                .userId(100)
                .originalName("avatar.png")
                .objectKey("profiles/100/avatar-abc.png")
                .contentType("image/png")
                .sizeBytes(4096L)
                .status(FileStatus.COMPLETED)
                .expiresAt(Instant.parse("2026-12-31T23:59:59Z"))
                .build();
    }

    @Test
    void toResponse_mapsAllFields_urlsNull() {
        ProfilePictureMetadata metadata = buildMetadata();

        ProfilePictureResponse response = profilePictureMapper.toResponse(metadata);

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.userId()).isEqualTo(100);
        assertThat(response.originalName()).isEqualTo("avatar.png");
        assertThat(response.contentType()).isEqualTo("image/png");
        assertThat(response.sizeBytes()).isEqualTo(4096L);
        assertThat(response.status()).isEqualTo("COMPLETED");
        assertThat(response.downloadUrl()).isNull();
        assertThat(response.uploadUrl()).isNull();
    }

    @Test
    void toResponseWithDownloadUrl_mapsDownloadUrl_uploadUrlNull() {
        ProfilePictureMetadata metadata = buildMetadata();

        ProfilePictureResponse response = profilePictureMapper.toResponseWithDownloadUrl(
                metadata, "https://s3.example.com/download-avatar"
        );

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.userId()).isEqualTo(100);
        assertThat(response.downloadUrl()).isEqualTo("https://s3.example.com/download-avatar");
        assertThat(response.uploadUrl()).isNull();
    }

    @Test
    void toResponseWithUploadUrl_mapsUploadUrl_downloadUrlNull() {
        ProfilePictureMetadata metadata = buildMetadata();

        ProfilePictureResponse response = profilePictureMapper.toResponseWithUploadUrl(
                metadata, "https://s3.example.com/upload-avatar"
        );

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.userId()).isEqualTo(100);
        assertThat(response.downloadUrl()).isNull();
        assertThat(response.uploadUrl()).isEqualTo("https://s3.example.com/upload-avatar");
    }

    @Test
    void toResponse_statusEnumToString() {
        ProfilePictureMetadata metadata = buildMetadata();
        metadata.setStatus(FileStatus.COMPLETED);

        ProfilePictureResponse response = profilePictureMapper.toResponse(metadata);

        assertThat(response.status()).isEqualTo("COMPLETED");
    }

    @Test
    void toResponse_noDebateId() {
        ProfilePictureMetadata metadata = buildMetadata();

        ProfilePictureResponse response = profilePictureMapper.toResponse(metadata);

        for (Field field : ProfilePictureResponse.class.getDeclaredFields()) {
            assertThat(field.getName()).isNotEqualTo("debateId");
        }
        assertThat(response.id()).isEqualTo(1);
    }
}
