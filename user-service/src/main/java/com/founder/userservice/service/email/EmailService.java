package com.founder.userservice.service.email;

import com.founder.userservice.dto.request.authentication.ResendEmailRequest;
import com.founder.userservice.exception.error.email.EmailException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final RestClient resendRestClient;
    private final TemplateEngine templateEngine;

    @Value("${app.mail.from:noreply@mail.contraz.app}")
    private String mailFrom;

    public void sendActivationEmail(String to, String token) {
        sendEmail(to, "Account Activation", "activate_account", token);
    }

    public void sendEmailChangeEmail(String to, String token) {
        sendEmail(to, "Email Change Confirmation", "email_change", token);
    }

    public void sendPasswordChangeEmail(String to, String token) {
        sendEmail(to, "Password Change Confirmation", "password_change", token);
    }

    public void sendPasswordResetEmail(String to, String token) {
        sendEmail(to, "Password Reset", "password_reset", token);
    }

    private void sendEmail(String to, String subject, String template, String token) {
        try {
            Context context = new Context();
            context.setVariable("token", token);
            String html = templateEngine.process(template, context);

            ResendEmailRequest request = new ResendEmailRequest(
                    mailFrom, List.of(to), subject, html);

            resendRestClient.post()
                    .uri("/emails")
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new EmailException(BusinessErrorCodes.EMAIL_SEND_FAILED, e);
        }
    }
}
