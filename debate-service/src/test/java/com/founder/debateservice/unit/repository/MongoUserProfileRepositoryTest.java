package com.founder.debateservice.unit.repository;

import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.mongodb.client.result.UpdateResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MongoUserProfileRepositoryTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private MongoUserProfileRepository repository;

    @Test
    void propagateUserUpdate_shouldUpdateAll5Collections() {
        repository.propagateUserUpdate(1, "John", "Doe", "johndoe");

        ArgumentCaptor<String> collectionCaptor = ArgumentCaptor.forClass(String.class);
        verify(mongoTemplate, times(5)).updateMulti(any(Query.class), any(Update.class), collectionCaptor.capture());
        assertThat(collectionCaptor.getAllValues()).containsExactlyInAnyOrder(
                "debate_messages", "debate_arguments", "debate_reactions", "debate_sessions", "debate_participants");
    }

    @Test
    void propagateProfilePicture_shouldUpdateAll5Collections() {
        repository.propagateProfilePicture(1, "pic-123");

        ArgumentCaptor<String> collectionCaptor = ArgumentCaptor.forClass(String.class);
        verify(mongoTemplate, times(5)).updateMulti(any(Query.class), any(Update.class), collectionCaptor.capture());
        assertThat(collectionCaptor.getAllValues()).containsExactlyInAnyOrder(
                "debate_messages", "debate_arguments", "debate_reactions", "debate_sessions", "debate_participants");
    }

    @Test
    void anonymizeAllEmbeds_shouldUpdateAll5Collections() {
        repository.anonymizeAllEmbeds(1);

        ArgumentCaptor<String> collectionCaptor = ArgumentCaptor.forClass(String.class);
        verify(mongoTemplate, times(5)).updateMulti(any(Query.class), any(Update.class), collectionCaptor.capture());
        assertThat(collectionCaptor.getAllValues()).containsExactlyInAnyOrder(
                "debate_messages", "debate_arguments", "debate_reactions", "debate_sessions", "debate_participants");
    }

    @Test
    void markDeactivated_shouldSetAllPIIToNull() {
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
        ArgumentCaptor<Class<?>> classCaptor = ArgumentCaptor.forClass(Class.class);

        repository.markDeactivated(1);

        verify(mongoTemplate, times(1)).updateFirst(queryCaptor.capture(), updateCaptor.capture(), classCaptor.capture());
        assertThat(classCaptor.getValue()).isEqualTo(UserProfileDocument.class);
        assertThat(queryCaptor.getValue().getQueryObject().get("userId")).isNotNull();

        Map<String, Object> setMap = extractSetMap(updateCaptor.getValue());
        assertThat(setMap).containsEntry("accountStatus", "DEACTIVATED");
        assertThat(setMap).containsEntry("firstName", "[Anonymous User]");
        assertThat(setMap).containsEntry("lastName", "");
        assertThat(setMap).containsEntry("userName", "[Anonymous User]");
        assertThat(setMap).containsEntry("email", null);
        assertThat(setMap).containsEntry("enabled", false);
        assertThat(setMap).containsEntry("bio", null);
        assertThat(setMap).containsEntry("education", null);
        assertThat(setMap).containsEntry("profilePictureId", null);
        assertThat(setMap).containsEntry("location", null);
    }

    @Test
    void findByUserId_found_shouldReturnDocument() {
        var doc = UserProfileDocument.builder()
                .userId(1)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .build();
        when(mongoTemplate.findOne(any(Query.class), eq(UserProfileDocument.class))).thenReturn(doc);

        Optional<UserProfileDocument> result = repository.findByUserId(1);

        assertThat(result).isPresent();
        assertThat(result.get().getUserId()).isEqualTo(1);
    }

    @Test
    void findByUserId_notFound_shouldReturnEmpty() {
        when(mongoTemplate.findOne(any(Query.class), eq(UserProfileDocument.class))).thenReturn(null);

        Optional<UserProfileDocument> result = repository.findByUserId(99);

        assertThat(result).isEmpty();
    }

    @Test
    void upsertByUserId_shouldCallUpsert() {
        var doc = UserProfileDocument.builder()
                .userId(1)
                .firstName("John")
                .lastName("Doe")
                .userName("johndoe")
                .email("john@test.com")
                .enabled(true)
                .build();

        repository.upsertByUserId(doc);

        verify(mongoTemplate).upsert(any(Query.class), any(Update.class), eq(UserProfileDocument.class));
    }

    @Test
    void partialUpdate_allFields_shouldCallUpdateFirst() {
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(UserProfileDocument.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        repository.partialUpdate(1, "bio", "edu", "pic", "loc");

        ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate).updateFirst(any(Query.class), updateCaptor.capture(), eq(UserProfileDocument.class));

        Map<String, Object> setMap = extractSetMap(updateCaptor.getValue());
        assertThat(setMap).containsEntry("bio", "bio");
        assertThat(setMap).containsEntry("education", "edu");
        assertThat(setMap).containsEntry("profilePictureId", "pic");
        assertThat(setMap).containsEntry("location", "loc");
    }

    @Test
    void deleteByUserId_shouldRemove() {
        repository.deleteByUserId(1);

        verify(mongoTemplate).remove(any(Query.class), eq(UserProfileDocument.class));
    }

    private Map<String, Object> extractSetMap(Update update) {
        var updateObject = update.getUpdateObject();
        assertThat(updateObject.get("$set")).isInstanceOf(Map.class);
        return (Map<String, Object>) updateObject.get("$set");
    }
}
