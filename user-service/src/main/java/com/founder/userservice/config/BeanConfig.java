package com.founder.userservice.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.founder.userservice.entity.role.Role;
import com.founder.userservice.repository.role.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@RequiredArgsConstructor
public class BeanConfig {

    private final RoleRepository roleRepository;

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
    }

    @Bean
    public ApplicationRunner roleSeeder() {
        return args -> {
            List<String> roleNames = List.of("USER", "ADMIN");
            for (String name : roleNames) {
                if (roleRepository.findByName(name).isEmpty()) {
                    roleRepository.save(Role.builder().name(name).build());
                }
            }
        };
    }
}
