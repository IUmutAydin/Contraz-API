package com.founder.debateapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

// Debate App - Ana uygulama sınıfı
@SpringBootApplication
@EnableJpaAuditing
public class DebateAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(DebateAppApplication.class, args);
    }

}
