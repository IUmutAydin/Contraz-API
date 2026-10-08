package com.founder.debateservice.config;

import com.founder.debateservice.properties.LiveKitProperties;
import io.livekit.server.RoomServiceClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(LiveKitProperties.class)
public class LiveKitConfig {

    @Bean
    public RoomServiceClient roomServiceClient(LiveKitProperties properties) {
        return RoomServiceClient.createClient(
                properties.getApiUrl(),
                properties.getApiKey(),
                properties.getApiSecret());
    }
}
