package com.founder.debateapp.exception.error.club;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ClubAccessDeniedException extends DebateException {

    public ClubAccessDeniedException(String message) {
        super(BusinessErrorCodes.CLUB_ACCESS_DENIED, message);
    }
}
