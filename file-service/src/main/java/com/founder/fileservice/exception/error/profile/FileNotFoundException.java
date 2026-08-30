package com.founder.fileservice.exception.error.profile;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class FileNotFoundException extends FileException {

    public FileNotFoundException(Integer fileId) {
        super(BusinessErrorCodes.FILE_NOT_FOUND, "File not found with id: " + fileId);
    }

    public FileNotFoundException(String message) {
        super(BusinessErrorCodes.FILE_NOT_FOUND, message);
    }
}
