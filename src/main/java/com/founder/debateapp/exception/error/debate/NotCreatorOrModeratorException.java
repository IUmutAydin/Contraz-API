package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class NotCreatorOrModeratorException extends DebateException {

    public NotCreatorOrModeratorException() {
        super(BusinessErrorCodes.NOT_CREATOR_OR_MODERATOR);
    }

    public NotCreatorOrModeratorException(String message) {
        super(BusinessErrorCodes.NOT_CREATOR_OR_MODERATOR, message);
    }
}
