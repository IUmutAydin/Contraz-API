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
@Document(collection = "social_block_relations")
@CompoundIndex(name = "uq_block_source_target", def = "{'sourceUserId': 1, 'targetUserId': 1}", unique = true)
@CompoundIndex(name = "idx_block_source", def = "{'sourceUserId': 1}")
@CompoundIndex(name = "idx_block_target", def = "{'targetUserId': 1}")
public class BlockRelationDocument {

    @org.springframework.data.annotation.Id
    private String id;
    private String eventId;
    private Integer sourceUserId;
    private Integer targetUserId;
    private Instant occurredAt;
}
