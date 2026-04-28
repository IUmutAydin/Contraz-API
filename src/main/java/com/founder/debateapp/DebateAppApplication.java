package com.founder.debateapp;

import com.founder.debateapp.entity.role.Role;
import com.founder.debateapp.repository.role.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.mongodb.config.EnableMongoAuditing;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJpaAuditing
@EnableMongoAuditing
@EnableAsync
@EnableScheduling
public class DebateAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(DebateAppApplication.class, args);
    }

//    @Bean
//    public CommandLineRunner commandLineRunner(RoleRepository roleRepository) {
//        return args -> {
//            if (roleRepository.findByName("USER").isEmpty())
//                roleRepository.save(Role.builder()
//                        .name("USER")
//                        .build());
//        };
//    }
}
