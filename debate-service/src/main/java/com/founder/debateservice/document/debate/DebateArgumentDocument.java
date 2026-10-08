package com.founder.debateservice.document.debate;

import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import lombok.*;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "debate_arguments")
@CompoundIndex(name = "idx_debateId_argumentId", def = "{'session.debateId': 1, 'argumentId': 1}", unique = true)
@CompoundIndex(name = "idx_debateId_createdAt", def = "{'session.debateId': 1, 'createdAt': 1}")
@CompoundIndex(name = "idx_userId", def = "{'user.userId': 1}")
public class DebateArgumentDocument {

    @org.springframework.data.annotation.Id
    private String id;

    private String argumentId;
    private SessionEmbed session;
    private Integer participantId;
    private UserEmbed user;
    private String side;
    private String content;
    private String replyTo;
    private Instant createdAt;
    private Instant updatedAt;
    private boolean deleted;
}
