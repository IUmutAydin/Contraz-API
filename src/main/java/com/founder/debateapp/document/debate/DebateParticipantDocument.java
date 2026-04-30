package com.founder.debateapp.document.debate;

import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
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
@Document(collection = "debate_participants")
@CompoundIndex(name = "idx_debateId_userId_status", def = "{'session.debateId': 1, 'participants.user.userId': 1, 'participants.status': 1}")
@CompoundIndex(name = "idx_debateId_createdAt", def = "{'session.debateId': 1, 'participants.createdAt': 1}")
public class DebateParticipantDocument {

    @org.springframework.data.annotation.Id
    private String id;

    private SessionEmbed session;

    @Builder.Default
    private List<ParticipantItem> participants = new ArrayList<>();

    @Builder.Default
    private List<EventItem> events = new ArrayList<>();

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
