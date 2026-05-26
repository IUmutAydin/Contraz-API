package com.founder.fileservice.exception.error;

public class FileCorruptedException extends RuntimeException {

    public FileCorruptedException() {
        super("File content does not match the expected format (corrupted or spoofed file)");
    }
}
