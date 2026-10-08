package com.founder.debateservice.config;

import io.livekit.server.RoomServiceClient;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class TestLiveKitConfig {

    @Bean
    @Primary
    public RoomServiceClient roomServiceClient() {
        return Mockito.mock(RoomServiceClient.class);
    }
}
