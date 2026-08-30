package com.founder.debateapp.exception.error.voice;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class LiveKitApiException extends DebateException {

    public LiveKitApiException(String message) {
        super(BusinessErrorCodes.LIVEKIT_API_ERROR, message);
    }

    public LiveKitApiException(String message, Throwable cause) {
        super(BusinessErrorCodes.LIVEKIT_API_ERROR, message, cause);
    }
}
