package com.founder.userservice.config;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@NoArgsConstructor
@Component
@ConfigurationProperties(prefix = "app.legal-documents")
public class LegalDocumentProperties {

    private boolean requireAcceptanceForRegistration;
    private Document termsOfService = new Document();
    private Document communityGuidelines = new Document();

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Document {
        private String version;
        private String url;
        private String locale;
        private String effectiveAt;
    }
}
