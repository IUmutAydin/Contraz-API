package com.founder.debateservice.exception.error.voice;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class VoiceException extends BaseException {

    public VoiceException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public VoiceException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
