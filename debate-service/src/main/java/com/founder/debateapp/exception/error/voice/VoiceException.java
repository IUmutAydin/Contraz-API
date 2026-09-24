package com.founder.debateapp.exception.error.voice;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class VoiceException extends BaseException {

    public VoiceException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public VoiceException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
