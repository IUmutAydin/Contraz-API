package com.founder.debateservice.document.redis;

import com.redis.om.spring.annotations.Document;
import com.redis.om.spring.annotations.Indexed;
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
@Document
public class CachedPresenceDocument {

    @Id
    private Integer userId;

    @Indexed
    private String status;

    private Instant lastSeen;

    private Integer currentDebate;

    private String sessionId;
}
