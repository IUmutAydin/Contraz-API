package com.founder.notificationservice.exception.error.notification;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;

public class InvalidNotificationRequestException extends NotificationException {

    public InvalidNotificationRequestException(String message) {
        super(BusinessErrorCodes.INVALID_REQUEST, message);
    }
}
