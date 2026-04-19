package com.founder.debateapp.service.auth;

import com.founder.debateapp.dto.request.auth.RegistrationRequest;
import com.founder.debateapp.entity.user.Token;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.mapper.UserMapper;
import com.founder.debateapp.repository.role.RoleRepository;
import com.founder.debateapp.repository.user.TokenRepository;
import com.founder.debateapp.repository.user.UserRepository;
import com.founder.debateapp.service.email.EmailService;
import com.founder.debateapp.service.email.EmailTemplateName;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final TokenRepository tokenRepository;
    private final EmailService emailService;

    public void register(RegistrationRequest request) {
        var userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("User role not found"));

        User user = userMapper.toUser(request);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setEnabled(false);
        user.setAccountLocked(false);
        user.setRoles(List.of(userRole));

        userRepository.save(user);
        sendValidationEmail(user);
    }

    private void sendValidationEmail(User user) {
        var newToken = generateAndSaveActivationToken(user);

        try {
            emailService.sendEmail(
                    user.getEmail(),
                    user.getFirstName(),
                    EmailTemplateName.ACTIVATE_ACCOUNT,
                    newToken,
                    "Account Activation"
            );
        } catch (jakarta.mail.MessagingException e) {
            throw new IllegalStateException("Failed to send activation email", e);
        }
    }

    private String generateAndSaveActivationToken(User user) {
        String generatedToken = generateActivationCode(6);
        var token = Token.builder()
                .token(generatedToken)
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .user(user)
                .build();

        tokenRepository.save(token);

        return generatedToken;
    }

    private String generateActivationCode(int length) {
        StringBuilder codeBuilder = new StringBuilder();
        var sr = new SecureRandom();

        for (int i = 0; i < length; i++) {
            codeBuilder.append(Integer.toString(sr.nextInt(0, 10)));
        }

        return codeBuilder.toString();
    }
}
