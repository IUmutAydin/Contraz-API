// ReactionService unit test — delegate to DebateReactionMongoRepository
package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.dto.response.debate.ReactionResponse;
import com.founder.debateservice.dto.response.debate.ReactionResponse.UserInfo;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateReactionMongoRepository;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.ReactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReactionServiceTest {

    @Mock
    private DebateReactionMongoRepository repository;

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private DebateDocumentHelper helper;

    @InjectMocks
    private ReactionService service;

    @Test
    void getReactionsByArgument_success_shouldReturnMappedResponses() {
        var doc1 = DebateReactionDocument.builder()
                .argumentId("arg-1")
                .session(SessionEmbed.builder().debateId(1).build())
                .user(UserEmbed.builder().userId(10).firstName("John").lastName("Doe").userName("johndoe").build())
                .type("LIKE")
                .createdAt(Instant.now())
                .build();
        var doc2 = DebateReactionDocument.builder()
                .argumentId("arg-1")
                .session(SessionEmbed.builder().debateId(1).build())
                .user(UserEmbed.builder().userId(20).firstName("Jane").lastName("Smith").userName("janesmith").build())
                .type("FIRE")
                .createdAt(Instant.now())
                .build();
        var r1 = new ReactionResponse("arg-1", new UserInfo(10, "John", "Doe", "johndoe", null), "LIKE", Instant.now());
        var r2 = new ReactionResponse("arg-1", new UserInfo(20, "Jane", "Smith", "janesmith", null), "FIRE", Instant.now());

        doNothing().when(helper).ensureReadAccess(1, 10);
        when(repository.findReactionsByArgumentId(1, "arg-1")).thenReturn(List.of(doc1, doc2));
        when(documentMapper.toReactionResponse(doc1)).thenReturn(r1);
        when(documentMapper.toReactionResponse(doc2)).thenReturn(r2);

        var result = service.getReactionsByArgument(1, "arg-1", 10);

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).isEqualTo(r1);
        assertThat(result.get(1)).isEqualTo(r2);
    }

    @Test
    void getReactionsByArgument_accessDenied_shouldThrow() {
        doThrow(new DebateException(DEBATE_ACCESS_FORBIDDEN)).when(helper).ensureReadAccess(1, 10);

        assertThatThrownBy(() -> service.getReactionsByArgument(1, "arg-1", 10))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void findReactionCountsByArgumentIds_success_shouldDelegate() {
        var counts = Map.of(
                "arg1", Map.of("LIKE", 3, "FIRE", 1),
                "arg2", Map.of("LIKE", 2)
        );
        when(repository.findReactionCountsByArgumentIds(1, List.of("arg1", "arg2"))).thenReturn(counts);

        var result = service.findReactionCountsByArgumentIds(1, List.of("arg1", "arg2"));

        assertThat(result).isEqualTo(counts);
        assertThat(result).hasSize(2);
        verify(repository).findReactionCountsByArgumentIds(1, List.of("arg1", "arg2"));
    }

    @Test
    void findReactionCountsByArgumentIds_emptyList_shouldReturnEmptyMap() {
        when(repository.findReactionCountsByArgumentIds(1, List.of())).thenReturn(Map.of());

        var result = service.findReactionCountsByArgumentIds(1, List.of());

        assertThat(result).isEmpty();
    }

    @Test
    void save_shouldCallRepository() {
        var doc = DebateReactionDocument.builder().argumentId("arg1").build();

        service.save(doc);

        verify(repository).save(doc);
    }

    @Test
    void bulkSave_shouldDelegateToRepositoryUpsert() {
        var doc = DebateReactionDocument.builder().argumentId("arg1").build();

        service.bulkSave(List.of(doc));

        verify(repository).bulkUpsert(List.of(doc));
    }

    @Test
    void delete_shouldDelegate() {
        service.delete(1, "arg1", 10);

        verify(repository).deleteByArgumentIdAndUserId(1, "arg1", 10);
    }
}
