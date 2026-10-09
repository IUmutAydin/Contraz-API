package com.founder.userservice.config;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@ConfigurationProperties(prefix = "app.oauth.providers")
public class OAuthProviderProperties {

    private Provider google = new Provider();
    private Provider apple = new Provider();

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Provider {
        private List<String> audiences = List.of();
        private String clientId;
        private String clientSecret;
        private String teamId;
        private String keyId;
        private String privateKey;
    }
}
