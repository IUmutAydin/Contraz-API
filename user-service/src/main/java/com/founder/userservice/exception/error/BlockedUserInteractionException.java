package com.founder.userservice.exception.error;

public class BlockedUserInteractionException extends RuntimeException {
    public BlockedUserInteractionException(String message) {
        super(message);
    }
}
