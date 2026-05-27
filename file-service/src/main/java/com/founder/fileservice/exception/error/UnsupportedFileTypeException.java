package com.founder.fileservice.exception.error;

public class UnsupportedFileTypeException extends RuntimeException {

    private final String contentType;
    private final String extension;

    public UnsupportedFileTypeException(String contentType, String extension) {
        super("Unsupported file type: content-type='" + contentType + "', extension='" + extension + "'");
        this.contentType = contentType;
        this.extension = extension;
    }

    public String getContentType() {
        return contentType;
    }

    public String getExtension() {
        return extension;
    }
}
