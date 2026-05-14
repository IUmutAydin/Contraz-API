package com.founder.userservice.config;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.InputStream;

@TestConfiguration
public class TestMailConfig {

    @Bean
    @Primary
    public JavaMailSender javaMailSender() {
        return new JavaMailSender() {
            @Override
            public MimeMessage createMimeMessage() {
                return new MimeMessage((Session) null);
            }

            @Override
            public MimeMessage createMimeMessage(InputStream content) {
                return new MimeMessage((Session) null);
            }

            @Override
            public void send(MimeMessage... mimeMessages) {
            }

            @Override
            public void send(org.springframework.mail.SimpleMailMessage simpleMessage) {
            }

            @Override
            public void send(org.springframework.mail.SimpleMailMessage... simpleMessages) {
            }
        };
    }
}
