package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.config.OAuthProviderConfig;
import com.founder.userservice.config.ResendConfig;
import com.founder.userservice.service.oauth.AppleOAuthProviderTokenClient;
import com.founder.userservice.service.oauth.GoogleOAuthProviderTokenClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthProviderTokenClientWiringTest {

    @Test
    void providerTokenClientsResolveTheirQualifiedRestClientAmongMultipleBeans() {
        new ApplicationContextRunner()
                .withUserConfiguration(OAuthProviderTokenClientConfiguration.class)
                .withPropertyValues("app.resend.api-key=test-key")
                .withInitializer(context -> context.getBeanFactory()
                        .setConversionService(ApplicationConversionService.getSharedInstance()))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(AppleOAuthProviderTokenClient.class);
                    assertThat(context).hasSingleBean(GoogleOAuthProviderTokenClient.class);
                    assertThat(context).hasBean("oauthJwksRestClient");
                    assertThat(context).hasBean("oauthProviderRestClient");
                    assertThat(context).hasBean("resendRestClient");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @Import({
            OAuthProviderConfig.class,
            ResendConfig.class,
            AppleOAuthProviderTokenClient.class,
            GoogleOAuthProviderTokenClient.class
    })
    static class OAuthProviderTokenClientConfiguration {
    }
}
