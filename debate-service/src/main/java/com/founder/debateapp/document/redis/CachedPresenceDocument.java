package com.founder.debateapp.document.redis;

import com.redis.om.spring.annotations.Document;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(timeToLive = 60)
public class CachedPresenceDocument {

    @Id
    private Integer userId;

    private String status;

    private Instant lastSeen;

    private Integer currentDebate;
}
