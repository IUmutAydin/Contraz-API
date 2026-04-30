package com.founder.debateapp.document.debate;

import com.founder.debateapp.document.debate.embed.MessageItem;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "debate_chat")
@CompoundIndex(name = "idx_debateId_msgId", def = "{'session.debateId': 1, 'messages.messageId': 1}")
@CompoundIndex(name = "idx_debateId_createdAt", def = "{'session.debateId': 1, 'messages.createdAt': 1}")
@CompoundIndex(name = "idx_debateId_userId", def = "{'session.debateId': 1, 'messages.user.userId': 1}")
public class DebateChatDocument {

    @org.springframework.data.annotation.Id
    private String id;

    private SessionEmbed session;

    @Builder.Default
    private List<MessageItem> messages = new ArrayList<>();

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
