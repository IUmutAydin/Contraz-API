package com.founder.debateapp.exception.error.club;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ClubNotSynchronizedException extends DebateException {

    public ClubNotSynchronizedException(Integer clubId) {
        super(BusinessErrorCodes.CLUB_NOT_SYNCHRONIZED, "Club is not synchronized yet: " + clubId);
    }
}
