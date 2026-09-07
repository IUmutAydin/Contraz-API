package com.founder.notificationservice.exception.error.notification;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class NotificationException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public NotificationException(BusinessErrorCodes errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public NotificationException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
