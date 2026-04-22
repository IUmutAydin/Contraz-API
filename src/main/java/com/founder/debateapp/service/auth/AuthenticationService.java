package com.founder.debateapp.service.auth;

import com.founder.debateapp.dto.request.auth.AuthenticationRequest;
import com.founder.debateapp.dto.request.auth.RegistrationRequest;
import com.founder.debateapp.dto.response.auth.AuthenticationResponse;
import com.founder.debateapp.entity.user.Token;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.ActivationTokenException;
import com.founder.debateapp.exception.error.OperationNotPermittedException;
import com.founder.debateapp.mapper.UserMapper;
import com.founder.debateapp.repository.role.RoleRepository;
import com.founder.debateapp.repository.user.TokenRepository;
import com.founder.debateapp.repository.user.UserRepository;
import com.founder.debateapp.security.JwtService;
import com.founder.debateapp.service.email.EmailService;
import com.founder.debateapp.service.email.EmailTemplateName;
import jakarta.mail.MessagingException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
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
    private final AuthenticationManager authenticationManager;
    private final JwtService jwt;

    public void register(RegistrationRequest request) throws MessagingException {
        if (userRepository.findByEmail(request.email()).isPresent()) {
            throw new OperationNotPermittedException("Email is already registered");
        }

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

    private void sendValidationEmail(User user) throws MessagingException {
        var newToken = generateAndSaveActivationToken(user);

        emailService.sendEmail(
                user.getEmail(),
                user.getFirstName(),
                EmailTemplateName.ACTIVATE_ACCOUNT,
                newToken,
                "Account Activation"
        );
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

    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        var auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email(),
                        request.password()
                )
        );

        var claims = new HashMap<String, Object>();
        var user = ((User) auth.getPrincipal());

        claims.put("fullname", user.fullName());
        var jwtToken = jwt.generateToken(claims, user);

        return new AuthenticationResponse(jwtToken);
    }

    @Transactional
    public void activate(String token) throws MessagingException {
        var newToken = tokenRepository.findByToken(token)
                .orElseThrow(() -> new ActivationTokenException("Invalid token"));

        if (newToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ActivationTokenException("Token has expired");
        }

        var user = newToken.getUser();

        user.setEnabled(true);
        userRepository.save(user);

        newToken.setValidatedAt(LocalDateTime.now());
        tokenRepository.save(newToken);
    }

    @Transactional
    public void resendActivation(String email) throws MessagingException {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (user.isEnabled()) {
            throw new OperationNotPermittedException("Account is already activated");
        }

        sendValidationEmail(user);
    }
}
