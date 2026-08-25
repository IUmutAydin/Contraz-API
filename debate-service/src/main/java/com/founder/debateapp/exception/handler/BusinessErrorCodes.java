package com.founder.debateapp.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    NO_CODE(0, NOT_IMPLEMENTED, "No code"),

    DEBATE_NOT_FOUND(400, NOT_FOUND, "Debate not found"),
    DEBATE_NOT_LIVE(401, FORBIDDEN, "Debate is not live"),
    DEBATE_ACCESS_DENIED(402, FORBIDDEN, "You do not have access to this debate"),
    NOT_PARTICIPANT(403, FORBIDDEN, "You are not a participant of this debate"),
    OBSERVER_NOT_ALLOWED(404, FORBIDDEN, "Observers cannot perform this action"),
    NOT_OWNER(405, FORBIDDEN, "You can only modify your own content"),
    ARGUMENT_NOT_FOUND(406, NOT_FOUND, "Argument not found"),
    MESSAGE_NOT_FOUND(407, NOT_FOUND, "Message not found"),
    JOIN_REQUEST_ALREADY_PENDING(408, BAD_REQUEST, "You already have a pending join request"),
    NOT_CREATOR_OR_MODERATOR(409, FORBIDDEN, "Only creator or moderator can perform this action"),
    CANNOT_REMOVE_CREATOR_ROLE(410, BAD_REQUEST, "Cannot remove creator role"),
    INVALID_DEBATE_STATUS(411, BAD_REQUEST, "Invalid debate status for this operation"),
    NOT_CREATOR(412, FORBIDDEN, "Only the creator can perform this action"),
    DEBATE_FULL(413, BAD_REQUEST, "Debate has reached maximum participant capacity"),
    TAG_NOT_FOUND(414, NOT_FOUND, "Tag not found"),
    ONLY_OBSERVER_CAN_VOTE(415, FORBIDDEN, "Only observers can vote"),
    DUPLICATE_REACTION(416, BAD_REQUEST, "You have already reacted to this argument"),
    REACTION_NOT_FOUND(417, NOT_FOUND, "Reaction not found"),
    VOTING_NOT_OPEN(418, FORBIDDEN, "Voting is not open for this debate"),

    LIVEKIT_API_ERROR(419, SERVICE_UNAVAILABLE, "LiveKit API call failed"),
    VOICE_NOT_AVAILABLE(420, SERVICE_UNAVAILABLE, "Voice chat is not available for this debate"),
    PARTICIPANT_NOT_KICKED(421, BAD_REQUEST, "Participant is not kicked"),
    KICKED_PARTICIPANT(422, FORBIDDEN, "Kicked participants cannot rejoin this debate"),
    USER_CANNOT_BE_INVITED(423, FORBIDDEN, "User cannot be invited to this debate"),
    ;

    @Getter
    private final int code;
    @Getter
    private final String description;
    @Getter
    private final HttpStatus httpStatus;

    BusinessErrorCodes(int code, HttpStatus httpStatus, String description) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.description = description;
    }
}
