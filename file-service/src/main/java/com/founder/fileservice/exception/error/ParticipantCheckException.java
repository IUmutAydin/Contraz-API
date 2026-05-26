package com.founder.fileservice.exception.error;

public class ParticipantCheckException extends RuntimeException {

    public ParticipantCheckException(Integer debateId, Integer userId) {
        super("User " + userId + " is not an accepted participant of debate " + debateId);
    }
}
