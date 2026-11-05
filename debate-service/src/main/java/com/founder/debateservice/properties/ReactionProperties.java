package com.founder.debateservice.properties;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "reactions")
public class ReactionProperties {

    private long maxCountCells = 4096;

    @PostConstruct
    void validateMaxCountCells() {
        if (maxCountCells < 1) {
            throw new IllegalStateException("reactions.max-count-cells must be at least 1");
        }
    }
}
