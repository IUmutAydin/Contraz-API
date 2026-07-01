package com.founder.debateapp.document.debate;

import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "mic_audit_logs")
public class MicAuditDocument {

    @org.springframework.data.annotation.Id
    private String id;

    @Indexed
    private Integer debateId;

    @Indexed
    private Integer userId;

    private String action;
    private Integer byUserId;
    private String side;

    @Indexed
    @CreatedDate
    private Instant createdAt;
}
