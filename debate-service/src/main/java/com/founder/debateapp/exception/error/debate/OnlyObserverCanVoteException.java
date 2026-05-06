package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class OnlyObserverCanVoteException extends DebateException {

    public OnlyObserverCanVoteException() {
        super(BusinessErrorCodes.ONLY_OBSERVER_CAN_VOTE);
    }

    public OnlyObserverCanVoteException(String message) {
        super(BusinessErrorCodes.ONLY_OBSERVER_CAN_VOTE, message);
    }
}