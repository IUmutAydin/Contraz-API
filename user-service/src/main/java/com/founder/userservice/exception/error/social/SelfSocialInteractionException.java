package com.founder.userservice.exception.error.social;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class SelfSocialInteractionException extends UserException {
    public SelfSocialInteractionException(String message) {
        super(BusinessErrorCodes.SELF_SOCIAL_INTERACTION, message);
    }
}
