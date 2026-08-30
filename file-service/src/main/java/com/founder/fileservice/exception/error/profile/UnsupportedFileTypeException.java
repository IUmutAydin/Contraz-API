package com.founder.fileservice.exception.error.profile;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class UnsupportedFileTypeException extends FileException {

    private final String contentType;
    private final String extension;

    public UnsupportedFileTypeException(String contentType, String extension) {
        super(BusinessErrorCodes.UNSUPPORTED_FILE_TYPE,
                "Unsupported file type: content-type='" + contentType + "', extension='" + extension + "'");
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
