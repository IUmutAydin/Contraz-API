package com.founder.debateapp.service.core.email;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum EmailTemplateName {

    ACTIVATE_ACCOUNT("activate_account", "Account Activation"),
    EMAIL_CHANGE("email_change", "Email Change Verification"),
    PASSWORD_CHANGE("password_change", "Password Change Verification");

    private final String name;
    private final String subject;
}
