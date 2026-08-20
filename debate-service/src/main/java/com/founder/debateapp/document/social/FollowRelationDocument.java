package com.founder.debateapp.document.social;

import lombok.*;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "social_follow_relations")
@CompoundIndex(name = "uq_follow_source_target", def = "{'sourceUserId': 1, 'targetUserId': 1}", unique = true)
@CompoundIndex(name = "idx_follow_source", def = "{'sourceUserId': 1}")
@CompoundIndex(name = "idx_follow_target", def = "{'targetUserId': 1}")
public class FollowRelationDocument {

    @org.springframework.data.annotation.Id
    private String id;
    private String eventId;
    private Integer sourceUserId;
    private Integer targetUserId;
    private Instant occurredAt;
}
