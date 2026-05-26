package com.founder.fileservice.unit.mapper;

import com.founder.fileservice.dto.response.FileResponse;
import com.founder.fileservice.entity.FileMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import com.founder.fileservice.mapper.FileMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class FileMapperTest {

    private static FileMapper fileMapper;

    @BeforeAll
    static void setUp() {
        fileMapper = Mappers.getMapper(FileMapper.class);
    }

    private FileMetadata buildMetadata() {
        return FileMetadata.builder()
                .id(1)
                .debateId(10)
                .userId(100)
                .originalName("report.pdf")
                .objectKey("debates/10/files/report-abc.pdf")
                .contentType("application/pdf")
                .sizeBytes(2048L)
                .status(FileStatus.COMPLETED)
                .expiresAt(Instant.parse("2026-12-31T23:59:59Z"))
                .build();
    }

    @Test
    void toResponse_mapsAllFields_urlsNull() {
        FileMetadata metadata = buildMetadata();

        FileResponse response = fileMapper.toResponse(metadata);

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.debateId()).isEqualTo(10);
        assertThat(response.userId()).isEqualTo(100);
        assertThat(response.originalName()).isEqualTo("report.pdf");
        assertThat(response.objectKey()).isEqualTo("debates/10/files/report-abc.pdf");
        assertThat(response.contentType()).isEqualTo("application/pdf");
        assertThat(response.sizeBytes()).isEqualTo(2048L);
        assertThat(response.status()).isEqualTo("COMPLETED");
        assertThat(response.downloadUrl()).isNull();
        assertThat(response.uploadUrl()).isNull();
    }

    @Test
    void toResponseWithDownloadUrl_mapsDownloadUrl_uploadUrlNull() {
        FileMetadata metadata = buildMetadata();

        FileResponse response = fileMapper.toResponseWithDownloadUrl(metadata, "https://s3.example.com/download");

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.debateId()).isEqualTo(10);
        assertThat(response.downloadUrl()).isEqualTo("https://s3.example.com/download");
        assertThat(response.uploadUrl()).isNull();
    }

    @Test
    void toResponseWithUploadUrl_mapsUploadUrl_downloadUrlNull() {
        FileMetadata metadata = buildMetadata();

        FileResponse response = fileMapper.toResponseWithUploadUrl(metadata, "https://s3.example.com/upload");

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.debateId()).isEqualTo(10);
        assertThat(response.downloadUrl()).isNull();
        assertThat(response.uploadUrl()).isEqualTo("https://s3.example.com/upload");
    }

    @Test
    void toUploadedEvent_mapsFileId() {
        FileMetadata metadata = buildMetadata();

        FileUploadedEvent event = fileMapper.toUploadedEvent(metadata);

        assertThat(event.fileId()).isEqualTo(1);
    }

    @Test
    void toUploadedEvent_mapsAllFields() {
        FileMetadata metadata = buildMetadata();

        FileUploadedEvent event = fileMapper.toUploadedEvent(metadata);

        assertThat(event.fileId()).isEqualTo(1);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(100);
        assertThat(event.originalName()).isEqualTo("report.pdf");
        assertThat(event.objectKey()).isEqualTo("debates/10/files/report-abc.pdf");
        assertThat(event.contentType()).isEqualTo("application/pdf");
        assertThat(event.sizeBytes()).isEqualTo(2048L);
    }

    @Test
    void toDeletedEvent_mapsFileId() {
        FileMetadata metadata = buildMetadata();

        FileDeletedEvent event = fileMapper.toDeletedEvent(metadata);

        assertThat(event.fileId()).isEqualTo(1);
    }

    @Test
    void toDeletedEvent_mapsAllFields() {
        FileMetadata metadata = buildMetadata();

        FileDeletedEvent event = fileMapper.toDeletedEvent(metadata);

        assertThat(event.fileId()).isEqualTo(1);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(100);
        assertThat(event.objectKey()).isEqualTo("debates/10/files/report-abc.pdf");
    }

    @Test
    void toResponse_statusEnumToString() {
        FileMetadata metadata = buildMetadata();
        metadata.setStatus(FileStatus.COMPLETED);

        FileResponse response = fileMapper.toResponse(metadata);

        assertThat(response.status()).isEqualTo("COMPLETED");
    }
}
