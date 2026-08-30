package com.founder.debateapp.exception.error.club;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ClubIdImmutableException extends DebateException {

    public ClubIdImmutableException() {
        super(BusinessErrorCodes.CLUB_ID_IMMUTABLE);
    }
}
