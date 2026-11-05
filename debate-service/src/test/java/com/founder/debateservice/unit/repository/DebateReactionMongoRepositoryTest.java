package com.founder.debateservice.unit.repository;

import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.repository.mongo.DebateReactionMongoRepository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.FindAndReplaceOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateReactionMongoRepositoryTest {

    @Mock private MongoTemplate mongoTemplate;

    @Mock private BulkOperations bulkOperations;

    @Mock private AggregationResults<Document> aggregationResults;

    @InjectMocks private DebateReactionMongoRepository repository;

    @Test
    void findMyReactionTypesByArgumentIds_shouldMapGroupedTypes() {
        var mapped = new Document("_id", "arg1").append("type", "LIKE");
        var missingType = new Document("_id", "arg2");
        var missingId = new Document("type", "LIKE");
        when(mongoTemplate.aggregate(any(Aggregation.class), eq(DebateReactionDocument.class), eq(Document.class)))
                .thenReturn(aggregationResults);
        when(aggregationResults.getMappedResults()).thenReturn(List.of(mapped, missingType, missingId));

        var result = repository.findMyReactionTypesByArgumentIds(1, List.of("arg1", "arg2"), 10);

        assertThat(result).containsExactly(Map.entry("arg1", "LIKE"));

        var aggregationCaptor = ArgumentCaptor.forClass(Aggregation.class);
        verify(mongoTemplate).aggregate(aggregationCaptor.capture(),
                eq(DebateReactionDocument.class), eq(Document.class));
        assertThat(aggregationCaptor.getValue().toString())
                .contains("session.debateId", "argumentId", "user.userId");
    }

    @Test
    void findMyReactionTypesByArgumentIds_emptyArgumentIds_shouldNotQueryMongo() {
        assertThat(repository.findMyReactionTypesByArgumentIds(1, List.of(), 10)).isEmpty();

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void bulkUpsert_emptyList_shouldNotCreateOperations() {
        repository.bulkUpsert(List.of());

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void bulkUpsert_sameDocumentTwice_shouldReplaceByNaturalKeyWithoutDuplicates() {
        var doc = buildDocument(1, "arg1", 10);
        when(mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, DebateReactionDocument.class))
                .thenReturn(bulkOperations);

        repository.bulkUpsert(List.of(doc));
        repository.bulkUpsert(List.of(doc));

        var queryCaptor = ArgumentCaptor.forClass(Query.class);
        var optionsCaptor = ArgumentCaptor.forClass(FindAndReplaceOptions.class);
        verify(bulkOperations, times(2)).replaceOne(queryCaptor.capture(), eq(doc), optionsCaptor.capture());
        assertThat(optionsCaptor.getAllValues()).allSatisfy(options -> assertThat(options.isUpsert()).isTrue());

        var query = queryCaptor.getValue();
        assertThat(query.getQueryObject()).containsKeys("session.debateId", "argumentId", "user.userId");
        assertThat(query.getQueryObject().get("session.debateId")).isEqualTo(1);
        assertThat(query.getQueryObject().get("argumentId")).isEqualTo("arg1");
        assertThat(query.getQueryObject().get("user.userId")).isEqualTo(10);

        verify(bulkOperations, never()).insert(any());
        verify(bulkOperations, times(2)).execute();
    }

    private DebateReactionDocument buildDocument(Integer debateId, String argumentId, Integer userId) {
        return DebateReactionDocument.builder()
                .argumentId(argumentId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userId).firstName("John").build())
                .type("LIKE")
                .createdAt(Instant.now())
                .build();
    }
}
