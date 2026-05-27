package com.founder.fileservice.exception.error;

public class FileOwnershipException extends RuntimeException {

    public FileOwnershipException(Integer fileId, Integer userId) {
        super("User " + userId + " does not own file " + fileId);
    }
}
