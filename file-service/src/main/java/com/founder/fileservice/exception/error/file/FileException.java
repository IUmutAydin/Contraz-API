package com.founder.fileservice.exception.error.file;

import com.founder.fileservice.exception.error.BaseException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class FileException extends BaseException {

    public FileException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public FileException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
