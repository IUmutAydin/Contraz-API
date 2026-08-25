package com.founder.debateapp.exception.handler;

import com.founder.debateapp.exception.error.debate.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.*;

@RestControllerAdvice
@Order(1)
public class DebateExceptionHandler {

    @ExceptionHandler(DebateNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(DebateNotFoundException exp) {
        return buildResponse(DEBATE_NOT_FOUND, exp);
    }

    @ExceptionHandler(DebateNotLiveException.class)
    public ResponseEntity<ExceptionResponse> handleException(DebateNotLiveException exp) {
        return buildResponse(DEBATE_NOT_LIVE, exp);
    }

    @ExceptionHandler(DebateAccessDeniedException.class)
    public ResponseEntity<ExceptionResponse> handleException(DebateAccessDeniedException exp) {
        return buildResponse(DEBATE_ACCESS_DENIED, exp);
    }

    @ExceptionHandler(NotParticipantException.class)
    public ResponseEntity<ExceptionResponse> handleException(NotParticipantException exp) {
        return buildResponse(NOT_PARTICIPANT, exp);
    }

    @ExceptionHandler(ObserverNotAllowedException.class)
    public ResponseEntity<ExceptionResponse> handleException(ObserverNotAllowedException exp) {
        return buildResponse(OBSERVER_NOT_ALLOWED, exp);
    }

    @ExceptionHandler(NotOwnerException.class)
    public ResponseEntity<ExceptionResponse> handleException(NotOwnerException exp) {
        return buildResponse(NOT_OWNER, exp);
    }

    @ExceptionHandler(ArgumentNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(ArgumentNotFoundException exp) {
        return buildResponse(ARGUMENT_NOT_FOUND, exp);
    }

    @ExceptionHandler(MessageNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(MessageNotFoundException exp) {
        return buildResponse(MESSAGE_NOT_FOUND, exp);
    }

    @ExceptionHandler(InvalidDebateStatusException.class)
    public ResponseEntity<ExceptionResponse> handleException(InvalidDebateStatusException exp) {
        return buildResponse(INVALID_DEBATE_STATUS, exp);
    }

    @ExceptionHandler(NotCreatorException.class)
    public ResponseEntity<ExceptionResponse> handleException(NotCreatorException exp) {
        return buildResponse(NOT_CREATOR, exp);
    }

    @ExceptionHandler(NotCreatorOrModeratorException.class)
    public ResponseEntity<ExceptionResponse> handleException(NotCreatorOrModeratorException exp) {
        return buildResponse(NOT_CREATOR_OR_MODERATOR, exp);
    }

    @ExceptionHandler(AlreadyParticipantException.class)
    public ResponseEntity<ExceptionResponse> handleException(AlreadyParticipantException exp) {
        return buildResponse(JOIN_REQUEST_ALREADY_PENDING, exp);
    }

    @ExceptionHandler(CreatorRoleCannotBeRemovedException.class)
    public ResponseEntity<ExceptionResponse> handleException(CreatorRoleCannotBeRemovedException exp) {
        return buildResponse(CANNOT_REMOVE_CREATOR_ROLE, exp);
    }

    @ExceptionHandler(DebateFullException.class)
    public ResponseEntity<ExceptionResponse> handleException(DebateFullException exp) {
        return buildResponse(DEBATE_FULL, exp);
    }

    @ExceptionHandler(TagNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleException(TagNotFoundException exp) {
        return buildResponse(TAG_NOT_FOUND, exp);
    }

    @ExceptionHandler(OnlyObserverCanVoteException.class)
    public ResponseEntity<ExceptionResponse> handleException(OnlyObserverCanVoteException exp) {
        return buildResponse(ONLY_OBSERVER_CAN_VOTE, exp);
    }

    @ExceptionHandler(DuplicateReactionException.class)
    public ResponseEntity<ExceptionResponse> handleException(DuplicateReactionException exp) {
        return buildResponse(DUPLICATE_REACTION, exp);
    }

    @ExceptionHandler(VotingNotOpenException.class)
    public ResponseEntity<ExceptionResponse> handleException(VotingNotOpenException exp) {
        return buildResponse(VOTING_NOT_OPEN, exp);
    }

    @ExceptionHandler(ParticipantNotKickedException.class)
    public ResponseEntity<ExceptionResponse> handleException(ParticipantNotKickedException exp) {
        return buildResponse(PARTICIPANT_NOT_KICKED, exp);
    }

    @ExceptionHandler(KickedParticipantException.class)
    public ResponseEntity<ExceptionResponse> handleException(KickedParticipantException exp) {
        return buildResponse(KICKED_PARTICIPANT, exp);
    }

    @ExceptionHandler(UserCannotBeInvitedException.class)
    public ResponseEntity<ExceptionResponse> handleException(UserCannotBeInvitedException exp) {
        return buildResponse(USER_CANNOT_BE_INVITED, exp);
    }

    private ResponseEntity<ExceptionResponse> buildResponse(BusinessErrorCodes code, RuntimeException exp) {
        return ResponseEntity.status(code.getHttpStatus()).body(
                ExceptionResponse.builder()
                        .timestamp(Instant.now())
                        .businessErrorCode(code.getCode())
                        .businessErrorDescription(code.getDescription())
                        .error(exp.getMessage())
                        .build()
        );
    }
}
