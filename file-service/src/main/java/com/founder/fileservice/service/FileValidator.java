package com.founder.fileservice.service;

import com.founder.fileservice.exception.error.FileTooLargeException;
import com.founder.fileservice.exception.error.UnsupportedFileTypeException;
import com.founder.fileservice.properties.S3Properties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class FileValidator {

    private final S3Properties s3Properties;

    private static final Map<String, String> CONTENT_TYPE_TO_EXTENSION = Map.ofEntries(
            Map.entry("application/pdf", "pdf"),
            Map.entry("image/png", "png"),
            Map.entry("image/jpeg", "jpg"),
            Map.entry("image/gif", "gif"),
            Map.entry("image/webp", "webp"),
            Map.entry("text/csv", "csv"),
            Map.entry("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
            Map.entry("application/vnd.openxmlformats-officedocument.presentationml.presentation", "pptx")
    );

    private static final Set<String> IMAGE_CONTENT_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "png", "jpg", "jpeg", "gif", "webp", "csv", "docx", "pptx"
    );

    private static final Map<String, String> EXTENSION_TO_MIME = Map.of(
            "pdf", "application/pdf",
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "gif", "image/gif",
            "webp", "image/webp",
            "csv", "text/csv",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    );

    
    public String preValidateProfilePicture(String fileName, String contentType, long sizeBytes) {
        if (!IMAGE_CONTENT_TYPES.contains(contentType)) {
            throw new UnsupportedFileTypeException(
                    contentType != null ? contentType : "unknown",
                    contentType != null ? contentType : "unknown"
            );
        }
        return preValidate(fileName, contentType, sizeBytes);
    }

    public String preValidate(String fileName, String contentType, long sizeBytes) {
        String extension = extractExtension(fileName);
        validateExtension(extension, fileName);
        validateContentType(contentType);
        validateExtensionMimeCompatibility(extension, contentType);
        validateSize(sizeBytes);
        return resolveExtension(contentType, extension);
    }

    private void validateExtension(String extension, String originalName) {
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new UnsupportedFileTypeException(
                    "unknown",
                    extension != null ? extension : (originalName != null ? originalName : "unknown")
            );
        }
    }

    private void validateContentType(String contentType) {
        if (contentType == null || !CONTENT_TYPE_TO_EXTENSION.containsKey(contentType)) {
            throw new UnsupportedFileTypeException(
                    contentType != null ? contentType : "unknown",
                    contentType != null ? contentType : "unknown"
            );
        }
    }

    
    private void validateExtensionMimeCompatibility(String extension, String contentType) {
        String expectedMime = EXTENSION_TO_MIME.get(extension);
        if (expectedMime != null && !expectedMime.equals(contentType)) {
            throw new UnsupportedFileTypeException(contentType, extension);
        }
    }

    private void validateSize(long actualSize) {
        long maxSize = s3Properties.upload().maxFileSizeBytes();
        if (actualSize > maxSize) {
            throw new FileTooLargeException(maxSize, actualSize);
        }
    }

    private String resolveExtension(String contentType, String fallback) {
        if (contentType != null) {
            var ext = CONTENT_TYPE_TO_EXTENSION.get(contentType);
            if (ext != null) return ext;
        }
        return fallback != null ? fallback : "bin";
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return null;
        }
        int lastDot = filename.lastIndexOf('.');
        var ext = filename.substring(lastDot + 1).toLowerCase();
        return ext.isEmpty() ? null : ext;
    }
}
