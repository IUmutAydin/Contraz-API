package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class CreatorRoleCannotBeRemovedException extends DebateException {

    public CreatorRoleCannotBeRemovedException() {
        super(BusinessErrorCodes.CANNOT_REMOVE_CREATOR_ROLE);
    }

    public CreatorRoleCannotBeRemovedException(String message) {
        super(BusinessErrorCodes.CANNOT_REMOVE_CREATOR_ROLE, message);
    }
}
