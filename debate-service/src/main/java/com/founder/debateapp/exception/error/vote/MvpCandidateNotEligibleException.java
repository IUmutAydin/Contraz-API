package com.founder.debateapp.exception.error.vote;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class MvpCandidateNotEligibleException extends DebateException {

    public MvpCandidateNotEligibleException() {
        super(BusinessErrorCodes.MVP_CANDIDATE_NOT_ELIGIBLE);
    }
}
