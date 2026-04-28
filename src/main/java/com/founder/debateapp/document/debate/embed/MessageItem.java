package com.founder.debateapp.document.debate.embed;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageItem {

    private String messageId;
    private UserEmbed user;
    private String content;
    private String type;
    private String replyTo;
    private Instant createdAt;
    private Instant editedAt;
    private Boolean deleted;
}
