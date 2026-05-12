package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.event.kafka.ProfileUpdatedEvent;
import com.founder.debateapp.event.kafka.UserCreatedEvent;
import com.founder.debateapp.event.kafka.UserDeletedEvent;
import com.founder.debateapp.event.kafka.UserSoftDeletedEvent;
import com.founder.debateapp.event.kafka.UserUpdatedEvent;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.sync.user.UserProfileSyncService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileSyncServiceTest {

    private static final List<String> USER_EMBED_COLLECTIONS = List.of(
            "debate_sessions", "debate_participants", "debate_chat", "debate_actions"
    );

    @Mock
    private MongoUserProfileRepository userProfileRepository;

    @Mock
    private UserProfileCacheService userProfileCacheService;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private UserProfileSyncService syncService;

    @Test
    void syncUserCreated_validEvent_shouldUpsertWithoutCache() {
        var event = new UserCreatedEvent(1, "a@b.com", "John", "Doe", "johndoe", true);
        var doc = UserProfileDocument.builder().userId(1).build();
        when(documentMapper.toUserProfileDocument(event)).thenReturn(doc);

        syncService.syncUserCreated(event);

        verify(documentMapper).toUserProfileDocument(event);
        verify(userProfileRepository).upsertByUserId(doc);
        verifyNoInteractions(userProfileCacheService);
    }

    @Test
    void syncUserUpdated_validEvent_shouldUpsertBulkUpdateAndRefreshCache() {
        var event = new UserUpdatedEvent(1, "a@b.com", "John", "Doe", "johndoe", true);
        var doc = UserProfileDocument.builder().userId(1).build();
        when(documentMapper.toUserProfileDocument(event)).thenReturn(doc);

        syncService.syncUserUpdated(event);

        verify(documentMapper).toUserProfileDocument(event);
        verify(userProfileRepository).upsertByUserId(doc);
        verify(userProfileRepository).bulkUpdateUserEmbed(
                USER_EMBED_COLLECTIONS, 1, "John", "Doe", "johndoe");
        verify(userProfileCacheService).refreshProfile(1, "John", "Doe", "johndoe", null);
    }

    @Test
    void syncUserUpdated_differentUser_shouldUseCorrectParams() {
        var event = new UserUpdatedEvent(42, "x@y.com", "Jane", "Smith", "janesmith", false);
        var doc = UserProfileDocument.builder().userId(42).build();
        when(documentMapper.toUserProfileDocument(event)).thenReturn(doc);

        syncService.syncUserUpdated(event);

        verify(userProfileRepository).upsertByUserId(doc);
        verify(userProfileRepository).bulkUpdateUserEmbed(
                USER_EMBED_COLLECTIONS, 42, "Jane", "Smith", "janesmith");
        verify(userProfileCacheService).refreshProfile(42, "Jane", "Smith", "janesmith", null);
    }

    @Test
    void syncProfileUpdated_validEvent_shouldPartialUpdateAndRefreshCache() {
        var event = new ProfileUpdatedEvent(1, "My bio", "MIT", "http://pic.jpg", "NYC");

        syncService.syncProfileUpdated(event);

        verify(userProfileRepository).partialUpdate(1, "My bio", "MIT", "http://pic.jpg", "NYC");
        verify(userProfileCacheService).refreshProfile(1, null, null, null, "http://pic.jpg");
    }

    @Test
    void syncProfileUpdated_nulls_shouldPassNullsThrough() {
        var event = new ProfileUpdatedEvent(5, null, null, null, null);

        syncService.syncProfileUpdated(event);

        verify(userProfileRepository).partialUpdate(5, null, null, null, null);
        verify(userProfileCacheService).refreshProfile(5, null, null, null, null);
    }

    @Test
    void syncUserSoftDeleted_validEvent_shouldMarkAndAnonymizeAndInvalidate() {
        var event = new UserSoftDeletedEvent(1);

        syncService.syncUserSoftDeleted(event);

        verify(userProfileRepository).markDeleted(1);
        verify(userProfileRepository).bulkAnonymizeUserEmbed(USER_EMBED_COLLECTIONS, 1);
        verify(userProfileCacheService).invalidateProfile(1);
    }

    @Test
    void syncUserDeleted_validEvent_shouldAnonymizeDeleteAndInvalidate() {
        var event = new UserDeletedEvent(1);

        syncService.syncUserDeleted(event);

        verify(userProfileRepository).bulkAnonymizeUserEmbed(USER_EMBED_COLLECTIONS, 1);
        verify(userProfileRepository).deleteByUserId(1);
        verify(userProfileCacheService).invalidateProfile(1);
    }

    @Test
    void syncUserDeleted_differentUserId_shouldUseCorrectUserId() {
        var event = new UserDeletedEvent(99);

        syncService.syncUserDeleted(event);

        verify(userProfileRepository).bulkAnonymizeUserEmbed(USER_EMBED_COLLECTIONS, 99);
        verify(userProfileRepository).deleteByUserId(99);
        verify(userProfileCacheService).invalidateProfile(99);
    }
}
