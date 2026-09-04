package com.founder.debateapp.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    AUTHENTICATION_REQUIRED(300, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(301, FORBIDDEN, "Access to this resource is denied"),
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
    PARTICIPANT_NOT_KICKED(420, BAD_REQUEST, "Participant is not kicked"),
    KICKED_PARTICIPANT(421, FORBIDDEN, "Kicked participants cannot rejoin this debate"),
    USER_CANNOT_BE_INVITED(422, FORBIDDEN, "User cannot be invited to this debate"),
    CLUB_NOT_FOUND(423, NOT_FOUND, "Club not found"),
    CLUB_ACCESS_DENIED(424, FORBIDDEN, "Club access denied"),
    INVALID_CLUB_SCOPE(425, BAD_REQUEST, "Invalid club debate scope"),
    CLUB_ID_IMMUTABLE(426, BAD_REQUEST, "Club id cannot be changed after debate creation"),
    CLUB_NOT_SYNCHRONIZED(427, SERVICE_UNAVAILABLE, "Club is not synchronized yet"),
    DATA_INTEGRITY_ERROR(428, CONFLICT, "Data integrity violation"),
    VALIDATION_ERROR(429, BAD_REQUEST, "Validation error"),
    INTERNAL_ERROR(430, INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
    MVP_CANDIDATE_NOT_ELIGIBLE(432, BAD_REQUEST, "MVP candidate must be an accepted participant"),
    SELF_VOTE_NOT_ALLOWED(433, BAD_REQUEST, "Participants cannot vote for themselves"),
    INVALID_PARAMETER(490, BAD_REQUEST, "Request parameter is invalid"),
    INVALID_REQUEST(491, BAD_REQUEST, "Request is invalid"),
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
