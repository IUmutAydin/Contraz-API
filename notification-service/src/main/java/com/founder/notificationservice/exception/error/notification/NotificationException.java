package com.founder.notificationservice.exception.error.notification;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class NotificationException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public NotificationException(BusinessErrorCodes errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public NotificationException(BusinessErrorCodes errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
