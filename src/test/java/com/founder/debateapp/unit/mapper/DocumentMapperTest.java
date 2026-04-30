package com.founder.debateapp.unit.mapper;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.*;
import com.founder.debateapp.dto.response.debate.*;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.fixture.DocumentFixture;
import com.founder.debateapp.fixture.UserFixture;
import com.founder.debateapp.mapper.DocumentMapper;
import org.mapstruct.factory.Mappers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentMapperTest {

    private DocumentMapper documentMapper;

    @BeforeEach
    void setUp() {
        documentMapper = Mappers.getMapper(DocumentMapper.class);
    }

    @Test
    void toUserEmbed_shouldMapFields() {
        User user = UserFixture.withId(1);
        UserEmbed embed = documentMapper.toUserEmbed(user);

        assertThat(embed.getUserId()).isEqualTo(1);
        assertThat(embed.getFirstName()).isEqualTo("Test");
        assertThat(embed.getLastName()).isEqualTo("User");
        assertThat(embed.getUserName()).isEqualTo("testuser");
    }

    @Test
    void toArgumentResponse_shouldMapFields() {
        ArgumentItem item = DocumentFixture.argumentItem("arg-1", 5, "FOR");
        ArgumentResponse response = documentMapper.toArgumentResponse(item);

        assertThat(response.argumentId()).isEqualTo("arg-1");
        assertThat(response.participantId()).isEqualTo(1);
        assertThat(response.userId()).isEqualTo(5);
        assertThat(response.firstName()).isEqualTo("Test");
        assertThat(response.lastName()).isEqualTo("User");
        assertThat(response.userName()).isEqualTo("test");
        assertThat(response.side()).isEqualTo("FOR");
        assertThat(response.content()).isEqualTo("Test argument content");
        assertThat(response.mediaUrl()).isNull();
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNull();
    }

    @Test
    void toChatMessageResponse_shouldMapFields() {
        MessageItem item = DocumentFixture.messageItem("msg-1", 3);
        ChatMessageResponse response = documentMapper.toChatMessageResponse(item);

        assertThat(response.messageId()).isEqualTo("msg-1");
        assertThat(response.userId()).isEqualTo(3);
        assertThat(response.firstName()).isEqualTo("Test");
        assertThat(response.lastName()).isEqualTo("User");
        assertThat(response.userName()).isEqualTo("test");
        assertThat(response.content()).isEqualTo("Test message");
        assertThat(response.replyTo()).isNull();
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.editedAt()).isNull();
        assertThat(response.deleted()).isFalse();
    }

    @Test
    void toParticipantResponse_shouldMapFields() {
        ParticipantItem item = DocumentFixture.participantItem(10, 5, "PARTICIPANT", "FOR", "ACCEPTED");
        ParticipantResponse response = documentMapper.toParticipantResponse(item);

        assertThat(response.id()).isEqualTo(10);
        assertThat(response.userId()).isEqualTo(5);
        assertThat(response.firstName()).isEqualTo("Test");
        assertThat(response.lastName()).isEqualTo("User");
        assertThat(response.userName()).isEqualTo("test");
        assertThat(response.role()).isEqualTo("PARTICIPANT");
        assertThat(response.side()).isEqualTo("FOR");
        assertThat(response.status()).isEqualTo("ACCEPTED");
        assertThat(response.createdAt()).isNotNull();
    }

    @Test
    void toListResponse_shouldMapFields() {
        DebateSessionDocument doc = DocumentFixture.publicSession(1);
        DebateListResponse response = documentMapper.toListResponse(doc, 5L);

        assertThat(response.debateId()).isEqualTo(1);
        assertThat(response.title()).isEqualTo("Test Debate");
        assertThat(response.topic()).isEqualTo("Test Topic");
        assertThat(response.status()).isEqualTo("WAITING");
        assertThat(response.format()).isEqualTo("OPEN");
        assertThat(response.visibility()).isEqualTo("PUBLIC");
        assertThat(response.tags()).containsExactly("test");
        assertThat(response.creatorFirstName()).isEqualTo("Creator");
        assertThat(response.creatorLastName()).isEqualTo("User");
        assertThat(response.creatorUserName()).isEqualTo("creator");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.participantCount()).isEqualTo(5L);
    }

    @Test
    void toDetailResponse_shouldMapFields() {
        DebateSessionDocument doc = DocumentFixture.publicSession(1);
        DebateDetailResponse response = documentMapper.toDetailResponse(doc, 5L);

        assertThat(response.debateId()).isEqualTo(1);
        assertThat(response.title()).isEqualTo("Test Debate");
        assertThat(response.slug()).isEqualTo("test-debate");
        assertThat(response.topic()).isEqualTo("Test Topic");
        assertThat(response.description()).isEqualTo("A test debate");
        assertThat(response.creatorId()).isEqualTo(1);
        assertThat(response.creatorFirstName()).isEqualTo("Creator");
        assertThat(response.creatorLastName()).isEqualTo("User");
        assertThat(response.creatorUserName()).isEqualTo("creator");
        assertThat(response.participantCount()).isEqualTo(5L);
    }

    @Test
    void toChatPageResponse_shouldWrapMessages() {
        var messages = List.of(
                new ChatMessageResponse("m1", 1, "A", "B", "u", "hello", null, null, null, false)
        );
        ChatPageResponse response = documentMapper.toChatPageResponse(messages, true, false);
        assertThat(response.messages()).hasSize(1);
        assertThat(response.hasOlder()).isTrue();
        assertThat(response.hasNewer()).isFalse();
    }

    @Test
    void toArgumentPageResponse_shouldWrapArguments() {
        var arguments = List.of(
                new ArgumentResponse("a1", 1, 2, "A", "B", "u", "FOR", "content", null, null, null)
        );
        ArgumentPageResponse response = documentMapper.toArgumentPageResponse(arguments, false, true);
        assertThat(response.arguments()).hasSize(1);
        assertThat(response.hasOlder()).isFalse();
        assertThat(response.hasNewer()).isTrue();
    }
}
