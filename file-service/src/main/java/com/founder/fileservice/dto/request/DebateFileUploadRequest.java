package com.founder.fileservice.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DebateFileUploadRequest(
        @NotNull @Positive @Schema(description = "ID of the debate this file belongs to", example = "5") Integer debateId,
        @NotBlank @Size(max = 255, message = "File name must be at most 255 characters") @Schema(description = "Original file name including extension", example = "research-paper.pdf") String fileName,
        @NotBlank @Size(max = 127, message = "Content type must be at most 127 characters") @Pattern(regexp = "^[a-z]+/[a-z0-9.+\\-]+$", message = "Content type must be a valid MIME type") @Schema(description = "MIME type of the file", example = "application/pdf") String contentType,
        @NotNull @Positive @Schema(description = "File size in bytes", example = "1048576") Long sizeBytes
) {}
