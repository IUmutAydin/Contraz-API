package com.founder.debateapp.properties;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Data
@Validated
@ConfigurationProperties(prefix = "livekit")
public class LiveKitProperties {

    @NotBlank
    private String url;

    @NotBlank
    private String apiUrl;

    @NotBlank
    private String apiKey;

    @NotBlank
    private String apiSecret;

    private String roomPrefix = "debate:";

    private int tokenTtlHours = 4;

    private Webhook webhook = new Webhook();

    @Data
    public static class Webhook {
        private boolean enabled = true;
    }
}
