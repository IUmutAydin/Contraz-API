package com.founder.debateservice.properties;

import jakarta.validation.constraints.Min;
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

    private int tokenTtlMinutes = 15;

    private int budgetSeconds = 180;

    @Min(1)
    private int maxSpeakers = 10;
}
