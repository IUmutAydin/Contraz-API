package com.founder.debateservice.document.redis;

import com.redis.om.spring.annotations.Document;
import com.redis.om.spring.annotations.Indexed;
import com.redis.om.spring.annotations.Searchable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(timeToLive = 43200)
public class LiveDebateDocument {

    @Id
    private Integer id;

    @Searchable
    private String title;

    @Indexed
    private String status;

    @Indexed
    private String format;

    @Indexed
    private String visibility;

    @Indexed
    private List<String> tags;

    @Indexed
    private Integer creatorId;

    @Indexed
    private Integer clubId;

    private String clubTitle;
    private String clubBannerRef;

    private Instant createdAt;

    private Integer maxParticipants;

    private Integer maxDebaters;
}
