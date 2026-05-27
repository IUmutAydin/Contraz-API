package com.founder.fileservice.unit.mapper;

import com.founder.fileservice.dto.response.DebateFileResponse;
import com.founder.fileservice.entity.DebateFileMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import com.founder.fileservice.mapper.DebateFileMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DebateFileMapperTest {

    private static DebateFileMapper debateFileMapper;

    @BeforeAll
    static void setUp() {
        debateFileMapper = Mappers.getMapper(DebateFileMapper.class);
    }

    private DebateFileMetadata buildMetadata() {
        return DebateFileMetadata.builder()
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
        DebateFileMetadata metadata = buildMetadata();

        DebateFileResponse response = debateFileMapper.toResponse(metadata);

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
        DebateFileMetadata metadata = buildMetadata();

        DebateFileResponse response = debateFileMapper.toResponseWithDownloadUrl(metadata, "https://s3.example.com/download");

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.debateId()).isEqualTo(10);
        assertThat(response.downloadUrl()).isEqualTo("https://s3.example.com/download");
        assertThat(response.uploadUrl()).isNull();
    }

    @Test
    void toResponseWithUploadUrl_mapsUploadUrl_downloadUrlNull() {
        DebateFileMetadata metadata = buildMetadata();

        DebateFileResponse response = debateFileMapper.toResponseWithUploadUrl(metadata, "https://s3.example.com/upload");

        assertThat(response.id()).isEqualTo(1);
        assertThat(response.debateId()).isEqualTo(10);
        assertThat(response.downloadUrl()).isNull();
        assertThat(response.uploadUrl()).isEqualTo("https://s3.example.com/upload");
    }

    @Test
    void toUploadedEvent_mapsFileId() {
        DebateFileMetadata metadata = buildMetadata();

        FileUploadedEvent event = debateFileMapper.toUploadedEvent(metadata);

        assertThat(event.fileId()).isEqualTo(1);
    }

    @Test
    void toUploadedEvent_mapsAllFields() {
        DebateFileMetadata metadata = buildMetadata();

        FileUploadedEvent event = debateFileMapper.toUploadedEvent(metadata);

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
        DebateFileMetadata metadata = buildMetadata();

        FileDeletedEvent event = debateFileMapper.toDeletedEvent(metadata);

        assertThat(event.fileId()).isEqualTo(1);
    }

    @Test
    void toDeletedEvent_mapsAllFields() {
        DebateFileMetadata metadata = buildMetadata();

        FileDeletedEvent event = debateFileMapper.toDeletedEvent(metadata);

        assertThat(event.fileId()).isEqualTo(1);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(100);
        assertThat(event.objectKey()).isEqualTo("debates/10/files/report-abc.pdf");
    }

    @Test
    void toResponse_statusEnumToString() {
        DebateFileMetadata metadata = buildMetadata();
        metadata.setStatus(FileStatus.COMPLETED);

        DebateFileResponse response = debateFileMapper.toResponse(metadata);

        assertThat(response.status()).isEqualTo("COMPLETED");
    }
}
