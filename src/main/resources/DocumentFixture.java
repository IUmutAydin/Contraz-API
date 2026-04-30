package com.founder.debateapp.fixture;

import com.founder.debateapp.document.debate.*;
import com.founder.debateapp.document.debate.embed.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class DocumentFixture {

    public static DebateSessionDocument.DebateSessionDocumentBuilder sessionBuilder(Integer debateId) {
        return DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Test Debate")
                .slug("test-debate")
                .description("Test description")
                .topic("Test topic")
                .status("DRAFT")
                .format("FREE")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(10)
                .creator(UserEmbed.builder().userId(1).firstName("Creator").lastName("User").userName("creator").build())
                .tags(List.of())
                .deleted(false);
    }

    public static DebateSessionDocument liveSession(Integer debateId) {
        return sessionBuilder(debateId).status("LIVE").startedAt(Instant.now()).build();
    }

    public static DebateSessionDocument publicSession(Integer debateId) {
        return sessionBuilder(debateId).build();
    }

    public static DebateSessionDocument privateSession(Integer debateId) {
        return sessionBuilder(debateId).visibility("PRIVATE").build();
    }

    public static DebateSessionDocument inviteOnlySession(Integer debateId) {
        return sessionBuilder(debateId).visibility("INVITE_ONLY").build();
    }

    public static UserEmbed userEmbed(Integer userId, String userName) {
        return UserEmbed.builder().userId(userId).firstName("Test").lastName("User").userName(userName).build();
    }

    public static ParticipantItem participantItem(Integer participantId, Integer userId, String role, String side, String status) {
        return ParticipantItem.builder()
                .participantId(participantId)
                .user(userEmbed(userId, "user" + userId))
                .role(role)
                .side(side)
                .status(status)
                .createdAt(Instant.now())
                .build();
    }

    public static DebateParticipantDocument participantDocument(Integer debateId, List<ParticipantItem> participants) {
        return DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).topic("Test").format("FREE").status("LIVE").build())
                .participants(participants)
                .events(new ArrayList<>())
                .build();
    }

    public static ArgumentItem argumentItem(String argumentId, Integer userId, String side) {
        return ArgumentItem.builder()
                .argumentId(argumentId)
                .participantId(1)
                .user(userEmbed(userId, "user" + userId))
                .side(side)
                .content("Test argument content")
                .createdAt(Instant.now())
                .build();
    }

    public static MessageItem messageItem(String messageId, Integer userId) {
        return MessageItem.builder()
                .messageId(messageId)
                .user(userEmbed(userId, "user" + userId))
                .content("Test message")
                .createdAt(Instant.now())
                .deleted(false)
                .build();
    }

    public static DebateChatDocument chatDocument(Integer debateId, List<MessageItem> messages) {
        return DebateChatDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).topic("Test").format("FREE").status("LIVE").build())
                .messages(messages)
                .build();
    }

    public static DebateActionDocument actionDocument(Integer debateId, List<ArgumentItem> arguments) {
        return DebateActionDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).topic("Test").format("FREE").status("LIVE").build())
                .arguments(arguments)
                .reactions(new ArrayList<>())
                .build();
    }
}
