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
@Document(collection = "debate_reactions")
@CompoundIndex(name = "idx_debateId_argId_userId", def = "{'session.debateId': 1, 'argumentId': 1, 'user.userId': 1}", unique = true)
@CompoundIndex(name = "idx_debateId_argId_type", def = "{'session.debateId': 1, 'argumentId': 1, 'type': 1}")
@CompoundIndex(name = "idx_userId", def = "{'user.userId': 1}")
public class DebateReactionDocument {

    @org.springframework.data.annotation.Id
    private String id;

    private String argumentId;
    private SessionEmbed session;
    private UserEmbed user;
    private String type;
    private Instant createdAt;
}
