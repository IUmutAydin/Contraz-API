package com.founder.debateapp.document.debate;

import com.founder.debateapp.document.debate.embed.ArgumentItem;
import com.founder.debateapp.document.debate.embed.ReactionItem;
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
@Document(collection = "debate_actions")
@CompoundIndex(name = "idx_debateId_argId", def = "{'session.debateId': 1, 'arguments.argumentId': 1}")
@CompoundIndex(name = "idx_debateId_createdAt", def = "{'session.debateId': 1, 'arguments.createdAt': 1}")
@CompoundIndex(name = "idx_debateId_reactionArgId_userId", def = "{'session.debateId': 1, 'reactions.argumentId': 1, 'reactions.user.userId': 1}")
public class DebateActionDocument {

    @org.springframework.data.annotation.Id
    private String id;

    private SessionEmbed session;

    @Builder.Default
    private List<ArgumentItem> arguments = new ArrayList<>();

    @Builder.Default
    private List<ReactionItem> reactions = new ArrayList<>();

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
