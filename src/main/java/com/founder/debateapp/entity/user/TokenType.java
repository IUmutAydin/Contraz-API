package com.founder.debateapp.entity.user;

import com.founder.debateapp.service.core.email.EmailTemplateName;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TokenType {
    ACTIVATE_ACCOUNT("activate_account", EmailTemplateName.ACTIVATE_ACCOUNT),
    EMAIL_CHANGE("email_change", EmailTemplateName.EMAIL_CHANGE),
    PASSWORD_CHANGE("password_change", EmailTemplateName.PASSWORD_CHANGE);

    private final String name;
    private final EmailTemplateName emailTemplate;
}
