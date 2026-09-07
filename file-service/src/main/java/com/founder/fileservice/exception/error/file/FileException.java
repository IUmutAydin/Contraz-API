package com.founder.fileservice.exception.error.file;

import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class FileException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public FileException(BusinessErrorCodes errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public FileException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
