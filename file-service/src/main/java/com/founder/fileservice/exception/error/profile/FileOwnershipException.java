package com.founder.fileservice.exception.error.profile;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class FileOwnershipException extends FileException {

    public FileOwnershipException(Integer fileId, Integer userId) {
        super(BusinessErrorCodes.FILE_OWNERSHIP_ERROR,
                "User " + userId + " does not own file " + fileId);
    }
}
