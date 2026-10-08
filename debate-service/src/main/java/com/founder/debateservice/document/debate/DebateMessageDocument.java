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
@Document(collection = "debate_messages")
@CompoundIndex(name = "idx_debateId_messageId", def = "{'session.debateId': 1, 'messageId': 1}", unique = true)
@CompoundIndex(name = "idx_debateId_createdAt", def = "{'session.debateId': 1, 'createdAt': 1}")
@CompoundIndex(name = "idx_debateId_userId", def = "{'session.debateId': 1, 'user.userId': 1}")
@CompoundIndex(name = "idx_userId", def = "{'user.userId': 1}")
public class DebateMessageDocument {

    @org.springframework.data.annotation.Id
    private String id;

    private String messageId;
    private SessionEmbed session;
    private UserEmbed user;
    private String content;
    private String replyTo;
    private Instant createdAt;
    private Instant editedAt;
    private boolean deleted;
}
