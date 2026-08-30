package com.founder.fileservice.exception.error;

import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class FileException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public FileException(BusinessErrorCodes errorCode) {
        super(errorCode.getDescription());
        this.errorCode = errorCode;
    }

    public FileException(BusinessErrorCodes errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public FileException(BusinessErrorCodes errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
