package com.founder.debateapp.fixture;

import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class DocumentFixture {

    private static UserEmbed userEmbed(int userId, String firstName) {
        return UserEmbed.builder()
                .userId(userId)
                .firstName(firstName)
                .lastName("User")
                .userName(firstName.toLowerCase())
                .build();
    }

    public static ArgumentItem argumentItem(String argumentId, int userId, String side) {
        return ArgumentItem.builder()
                .argumentId(argumentId)
                .participantId(1)
                .user(userEmbed(userId, "Test"))
                .side(side)
                .content("Test argument content")
                .mediaUrl(null)
                .createdAt(Instant.now())
                .updatedAt(null)
                .build();
    }

    public static MessageItem messageItem(String messageId, int userId) {
        return MessageItem.builder()
                .messageId(messageId)
                .user(userEmbed(userId, "Test"))
                .content("Test message")
                .replyTo(null)
                .createdAt(Instant.now())
                .editedAt(null)
                .deleted(false)
                .build();
    }

    public static ParticipantItem participantItem(int participantId, int userId, String role, String side, String status) {
        return ParticipantItem.builder()
                .participantId(participantId)
                .user(userEmbed(userId, "Test"))
                .side(side)
                .role(role)
                .status(status)
                .createdAt(Instant.now())
                .build();
    }

    public static DebateParticipantDocument participantDocument(Integer debateId, List<ParticipantItem> participants) {
        return DebateParticipantDocument.builder()
                .id("part-doc-" + debateId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(new ArrayList<>(participants))
                .events(new ArrayList<>())
                .build();
    }

    public static DebateSessionDocument publicSession(int debateId) {
        return DebateSessionDocument.builder()
                .id("session-" + debateId)
                .debateId(debateId)
                .title("Test Debate")
                .slug("test-debate")
                .description("A test debate")
                .topic("Test Topic")
                .status("WAITING")
                .format("OPEN")
                .visibility("PUBLIC")
                .language("tr")
                .maxParticipants(10)
                .durationMinutes(60)
                .tags(List.of("test"))
                .creator(UserEmbed.builder()
                        .userId(debateId)
                        .firstName("Creator")
                        .lastName("User")
                        .userName("creator")
                        .build())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    public static DebateSessionDocument inviteOnlySession(int debateId) {
        return DebateSessionDocument.builder()
                .id("session-" + debateId)
                .debateId(debateId)
                .title("Invite Only Debate")
                .slug("invite-only-debate")
                .description("An invite only debate")
                .topic("Test Topic")
                .status("WAITING")
                .format("OPEN")
                .visibility("INVITE_ONLY")
                .language("tr")
                .maxParticipants(10)
                .durationMinutes(60)
                .tags(List.of("test"))
                .creator(UserEmbed.builder()
                        .userId(debateId)
                        .firstName("Creator")
                        .lastName("User")
                        .userName("creator")
                        .build())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }
}
