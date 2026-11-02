package com.founder.debateservice.unit.mapper.document;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.mapper.document.DocumentMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentMapperDebatersTest {

    private final DocumentMapper mapper = Mappers.getMapper(DocumentMapper.class);

    @Test
    void toDetailResponse_shouldCarryMaxDebatersRoundTrip() {
        var event = new DebateCreatedEvent(1, "Debate", "desc", 10, 5,
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 50, null, 60, null, List.of(),
                null, null, null, 12);
        var creator = UserEmbed.builder().userId(10).build();

        var doc = mapper.toDebateSessionDocument(event, creator);
        var response = mapper.toDetailResponse(doc, 0, 0);

        assertThat(doc.getMaxDebaters()).isEqualTo(12);
        assertThat(response.maxParticipants()).isEqualTo(50);
        assertThat(response.maxDebaters()).isEqualTo(12);
    }

    @Test
    void updateFromEvent_shouldOverwriteMaxDebatersWhenPresent() {
        var doc = DebateSessionDocument.builder()
                .debateId(1)
                .maxParticipants(50)
                .maxDebaters(12)
                .build();
        var event = new DebateUpdatedEvent(1, "Debate", "desc", 10, Instant.now(),
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 60, null, 60, null, List.of(),
                false, null, null, null, 16);

        mapper.updateFromEvent(event, doc);

        assertThat(doc.getMaxParticipants()).isEqualTo(60);
        assertThat(doc.getMaxDebaters()).isEqualTo(16);
    }

    @Test
    void updateFromEvent_shouldKeepMaxDebatersWhenAbsent() {
        var doc = DebateSessionDocument.builder()
                .debateId(1)
                .maxDebaters(12)
                .build();
        var event = new DebateUpdatedEvent(1, "Debate", "desc", 10, Instant.now(),
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 60, null, 60, null, List.of(),
                false, null, null, null, null);

        mapper.updateFromEvent(event, doc);

        assertThat(doc.getMaxDebaters()).isEqualTo(12);
    }

    @Test
    void toDetailResponse_legacyDocumentWithoutMaxDebaters_shouldReturnNull() {
        var doc = DebateSessionDocument.builder()
                .debateId(1)
                .creator(UserEmbed.builder().userId(10).build())
                .build();

        var response = mapper.toDetailResponse(doc, 0, 0);

        assertThat(response.maxDebaters()).isNull();
    }
}
