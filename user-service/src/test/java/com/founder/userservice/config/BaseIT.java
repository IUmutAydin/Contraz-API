package com.founder.userservice.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.dto.request.legal.LegalAcceptanceRequest;
import com.founder.userservice.dto.request.legal.LegalDocumentAcceptanceRequest;
import com.founder.userservice.entity.legal.LegalDocumentKey;
import com.founder.userservice.repository.role.RoleRepository;
import com.founder.userservice.repository.authentication.TokenRepository;
import com.founder.userservice.repository.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.time.LocalDate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestResendConfig.class, TestKafkaConfig.class})
public abstract class BaseIT {

    static {
        PostgresTestContainer.getInstance();
    }

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected JdbcTemplate jdbcTemplate;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected RoleRepository roleRepository;
    @Autowired
    protected TokenRepository tokenRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresTestContainer::getJdbcUrl);
        registry.add("spring.datasource.username", PostgresTestContainer::getUsername);
        registry.add("spring.datasource.password", PostgresTestContainer::getPassword);
    }

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE oauth_revocation_jobs,
                               club_memberships,
                               clubs,
                               outbox_events,
                               refresh_tokens,
                               tokens,
                               user_profiles,
                               user_role,
                               users
                RESTART IDENTITY CASCADE
                """);
        if (roleRepository.findByName("USER").isEmpty()) {
            roleRepository.save(Role.builder().name("USER").build());
        }
    }

    protected User saveUser() {
        return saveUser("test@example.com", "Test", "User");
    }

    protected User saveUser(String email, String firstName, String lastName) {
        var role = roleRepository.findByName("USER").orElseThrow();
        return userRepository.save(User.builder()
                .firstName(firstName)
                .lastName(lastName)
                .userName(email.split("@")[0])
                .email(email)
                .birthDate(LocalDate.of(1990, 1, 1))
                .password(passwordEncoder.encode("Password123!"))
                .accountLocked(false)
                .enabled(true)
                .accountStatus(AccountStatus.ACTIVE)
                .roles(List.of(role))
                .build());
    }

    protected LegalAcceptanceRequest currentLegalAcceptanceRequest() {
        return new LegalAcceptanceRequest(List.of(
                new LegalDocumentAcceptanceRequest(
                        LegalDocumentKey.TERMS_OF_SERVICE, "terms-test-v1", "tr-TR"),
                new LegalDocumentAcceptanceRequest(
                        LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-test-v1", "tr-TR")
        ));
    }

    protected String toJson(Object obj) throws JsonProcessingException {
        return objectMapper.writeValueAsString(obj);
    }
}
