package com.founder.notificationservice.exception.error.notification;

import com.founder.notificationservice.exception.error.BaseException;
import com.founder.notificationservice.exception.handler.BusinessErrorCodes;

public class NotificationException extends BaseException {

    public NotificationException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public NotificationException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
