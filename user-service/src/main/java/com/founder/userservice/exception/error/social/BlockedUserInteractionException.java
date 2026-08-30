package com.founder.userservice.exception.error.social;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class BlockedUserInteractionException extends UserException {
    public BlockedUserInteractionException(String message) {
        super(BusinessErrorCodes.BLOCKED_USER_INTERACTION, message);
    }
}
