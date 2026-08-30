package com.founder.fileservice.exception.error.file;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class FileStateInvalidException extends FileException {

    public FileStateInvalidException(Integer fileId) {
        super(BusinessErrorCodes.FILE_STATE_INVALID,
                "File cannot be confirmed in its current state: " + fileId);
    }

    public FileStateInvalidException(String message) {
        super(BusinessErrorCodes.FILE_STATE_INVALID, message);
    }
}
