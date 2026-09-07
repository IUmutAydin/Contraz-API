package com.founder.debateapp.exception.error.voice;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class VoiceException extends DebateException {

    public VoiceException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public VoiceException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
