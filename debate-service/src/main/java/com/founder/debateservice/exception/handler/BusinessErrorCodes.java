package com.founder.debateservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    DEBATE_NOT_FOUND(400, NOT_FOUND, "Debate not found"),
    DEBATE_NOT_LIVE(401, FORBIDDEN, "Debate is not live"),
    DEBATE_ACCESS_FORBIDDEN(402, FORBIDDEN, "You do not have access to this debate"),
    DEBATE_STATE_INVALID(403, BAD_REQUEST, "Invalid debate state for this operation"),
    DEBATE_CAPACITY_REACHED(404, CONFLICT, "Debate has reached maximum participant capacity"),
    DEBATE_DEBATER_CAPACITY_REACHED(407, CONFLICT, "Debate has reached maximum debater capacity"),
    CREATOR_PERMISSION_REQUIRED(405, FORBIDDEN, "Only the creator can perform this action"),
    MANAGEMENT_PERMISSION_REQUIRED(406, FORBIDDEN, "Only creator or moderator can perform this action"),
    PARTICIPATION_REQUIRED(410, FORBIDDEN, "You are not a participant of this debate"),
    PARTICIPANT_CONFLICT(411, CONFLICT, "Participant is already in this debate"),
    PARTICIPANT_KICKED(412, FORBIDDEN, "Kicked participants cannot rejoin this debate"),
    PARTICIPANT_NOT_KICKED(413, BAD_REQUEST, "Participant is not kicked"),
    PARTICIPANT_STATE_INVALID(414, CONFLICT, "Invalid participant state for this operation"),
    OBSERVER_ACTION_FORBIDDEN(415, FORBIDDEN, "Observers cannot perform this action"),
    CREATOR_ROLE_PROTECTED(416, CONFLICT, "Cannot remove creator role"),
    INVITATION_NOT_ALLOWED(417, FORBIDDEN, "User cannot be invited to this debate"),
    CLUB_NOT_FOUND(420, NOT_FOUND, "Club not found"),
    CLUB_ACCESS_FORBIDDEN(421, FORBIDDEN, "Club access denied"),
    CLUB_SCOPE_INVALID(422, BAD_REQUEST, "Invalid club debate scope"),
    CLUB_ID_IMMUTABLE(423, BAD_REQUEST, "Club id cannot be changed after debate creation"),
    CONTENT_OWNER_REQUIRED(430, FORBIDDEN, "You can only modify your own content"),
    ARGUMENT_NOT_FOUND(431, NOT_FOUND, "Argument not found"),
    MESSAGE_NOT_FOUND(432, NOT_FOUND, "Message not found"),
    REACTION_ALREADY_EXISTS(433, BAD_REQUEST, "You have already reacted to this argument"),
    REACTION_NOT_FOUND(434, NOT_FOUND, "Reaction not found"),
    TAG_NOT_FOUND(435, NOT_FOUND, "Tag not found"),
    OBSERVER_SIDE_REQUIRED(440, FORBIDDEN, "Only OBSERVER-side participants can vote"),
    VOTING_NOT_OPEN(441, FORBIDDEN, "Voting is not open for this debate"),
    VOTING_STATE_INVALID(442, BAD_REQUEST, "Invalid voting state for this operation"),
    SELF_VOTE_FORBIDDEN(443, BAD_REQUEST, "Participants cannot vote for themselves"),
    MVP_CANDIDATE_INELIGIBLE(444, BAD_REQUEST, "MVP candidate must be an accepted FOR or AGAINST participant"),
    VOICE_PROVIDER_UNAVAILABLE(450, SERVICE_UNAVAILABLE, "Voice provider is unavailable"),
    VOICE_ACTION_FORBIDDEN(451, FORBIDDEN, "You are not allowed to perform this voice action"),
    VOICE_ROOM_NOT_FOUND(452, NOT_FOUND, "Voice room not found"),
    VOICE_PARTICIPANT_NOT_FOUND(453, NOT_FOUND, "Voice participant not found"),
    VOICE_EGRESS_NOT_FOUND(454, NOT_FOUND, "Voice egress not found"),
    VOICE_HAND_NOT_RAISED(455, CONFLICT, "Hand is not raised"),
    VOICE_BUDGET_EXHAUSTED(456, CONFLICT, "Voice budget is exhausted"),
    VOICE_RECORDING_NOT_READY(457, CONFLICT, "Voice recording is not ready"),
    MODERATION_TARGET_INVALID(470, BAD_REQUEST, "Moderation target is invalid"),
    MODERATION_EVIDENCE_FAILED(471, INTERNAL_SERVER_ERROR, "Failed to create moderation evidence"),
    VALIDATION_ERROR(490, BAD_REQUEST, "Validation failed"),
    RESOURCE_CONFLICT(491, CONFLICT, "Resource conflict"),
    SERVER_ERROR(492, INTERNAL_SERVER_ERROR, "Unexpected server error"),
    INVALID_PARAMETER(493, BAD_REQUEST, "Request parameter is invalid"),
    INVALID_REQUEST(494, BAD_REQUEST, "Request is invalid"),
    AUTHENTICATION_REQUIRED(495, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(496, FORBIDDEN, "Access to this resource is denied"),
    ;

    @Getter
    private final int code;
    @Getter
    private final String message;
    @Getter
    private final HttpStatus httpStatus;

    BusinessErrorCodes(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
