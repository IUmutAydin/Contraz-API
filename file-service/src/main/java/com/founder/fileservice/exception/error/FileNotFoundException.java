package com.founder.fileservice.exception.error;

public class FileNotFoundException extends RuntimeException {

    public FileNotFoundException(Integer fileId) {
        super("File not found with id: " + fileId);
    }

    public FileNotFoundException(String message) {
        super(message);
    }
}
