package com.founder.debateapp.document.debate;

import com.founder.debateapp.document.debate.embed.UserEmbed;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "debate_sessions")
@CompoundIndex(name = "idx_status_createdAt", def = "{'status': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_visibility_status_createdAt", def = "{'visibility': 1, 'status': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_creator_userId", def = "{'creator.userId': 1}")
@CompoundIndex(name = "idx_tags_status", def = "{'tags': 1, 'status': 1}")
public class DebateSessionDocument {

    @org.springframework.data.annotation.Id
    private String id;

    @Indexed(unique = true)
    private Integer debateId;

    private String title;
    private String slug;
    private String description;
    private String coverImageUrl;
    private String rules;
    private Integer minUpvotesToWin;

    private String topic;

    @Builder.Default
    private List<String> tags = new ArrayList<>();

    private UserEmbed creator;
    private String status;
    private String format;
    private String visibility;
    private String language;
    private Integer maxParticipants;
    private Instant scheduledAt;
    private Instant startedAt;
    private Instant endedAt;
    private Integer durationMinutes;

    @Builder.Default
    private boolean deleted = false;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
