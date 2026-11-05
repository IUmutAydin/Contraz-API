package com.founder.debateservice.properties;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "reactions")
public class ReactionProperties {

    private long maxCountCells = 4096;
    private List<String> popular = List.of("🔥", "❤", "👍", "👎", "👏", "😄", "🤔");

    @PostConstruct
    void validateMaxCountCells() {
        if (maxCountCells < 1) {
            throw new IllegalStateException("reactions.max-count-cells must be at least 1");
        }
    }
}
