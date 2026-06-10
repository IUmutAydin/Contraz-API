package com.founder.fileservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DebateFileUploadRequest(
        @NotNull @Schema(description = "ID of the debate this file belongs to", example = "5") Integer debateId,
        @NotBlank @Schema(description = "Original file name including extension", example = "research-paper.pdf") String fileName,
        @NotBlank @Schema(description = "MIME type of the file", example = "application/pdf") String contentType,
        @NotNull @Positive @Schema(description = "File size in bytes", example = "1048576") Long sizeBytes
) {}
