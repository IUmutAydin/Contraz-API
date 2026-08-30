package com.founder.fileservice.exception.error.file;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class FileAccessDeniedException extends FileException {

    public FileAccessDeniedException(Integer fileId, Integer userId) {
        super(BusinessErrorCodes.FILE_ACCESS_DENIED,
                "User " + userId + " does not have access to file " + fileId);
    }

    public FileAccessDeniedException(String message) {
        super(BusinessErrorCodes.FILE_ACCESS_DENIED, message);
    }
}
