package com.founder.debateservice.document.debate.embed;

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
    private String replyTo;
    private Instant createdAt;
    private Instant editedAt;
    private Boolean deleted;
}
