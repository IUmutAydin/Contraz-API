package com.founder.notificationservice.exception.error.notification;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;

public class NotificationNotFoundException extends NotificationException {

    public NotificationNotFoundException(String message) {
        super(BusinessErrorCodes.NOTIFICATION_NOT_FOUND, message);
    }
}
