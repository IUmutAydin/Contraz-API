// Tr: UserProfileSyncService unit testleri — 5 Kafka event tipi için MongoDB + Redis sync doğrular
package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.kafka.inbound.user.ProfileUpdatedEvent;
import com.founder.debateapp.kafka.inbound.user.UserCreatedEvent;
import com.founder.debateapp.kafka.inbound.user.UserDeletedEvent;
import com.founder.debateapp.kafka.inbound.user.UserSoftDeletedEvent;
import com.founder.debateapp.kafka.inbound.user.UserUpdatedEvent;
import com.founder.debateapp.mapper.document.DocumentMapper;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.sync.user.UserProfileSyncService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserProfileSyncServiceTest {

    @Mock
    private MongoUserProfileRepository userProfileRepository;

    @Mock
    private UserProfileCacheService userProfileCacheService;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private UserProfileSyncService syncService;

    @Test
    void syncUserCreated_shouldUpsert() {
        var event = new UserCreatedEvent(1, "a@b.com", "John", "Doe", "johndoe", true);
        var doc = UserProfileDocument.builder().userId(1).build();
        when(documentMapper.toUserProfileDocument(event)).thenReturn(doc);

        syncService.syncUserCreated(event);

        verify(documentMapper).toUserProfileDocument(event);
        verify(userProfileRepository).upsertByUserId(doc);
        verifyNoInteractions(userProfileCacheService);
    }

    @Test
    void syncUserUpdated_shouldUpsertAndPropagateAndRefreshCache() {
        var event = new UserUpdatedEvent(1, "a@b.com", "John", "Doe", "johndoe", true);
        var doc = UserProfileDocument.builder().userId(1).build();
        when(documentMapper.toUserProfileDocument(event)).thenReturn(doc);

        syncService.syncUserUpdated(event);

        verify(documentMapper).toUserProfileDocument(event);
        verify(userProfileRepository).upsertByUserId(doc);
        verify(userProfileRepository).propagateUserUpdate(1, "John", "Doe", "johndoe");
        verify(userProfileCacheService).refreshProfile(1, "John", "Doe", "johndoe", null);
    }

    @Test
    void syncProfileUpdated_shouldPartialUpdateAndPropagatePicture() {
        var event = new ProfileUpdatedEvent(1, "bio", "edu", "pic-1", "NYC");

        syncService.syncProfileUpdated(event);

        verify(userProfileRepository).partialUpdate(1, "bio", "edu", "pic-1", "NYC");
        verify(userProfileRepository).propagateProfilePicture(1, "pic-1");
        verify(userProfileCacheService).refreshProfile(1, null, null, null, "pic-1");
    }

    @Test
    void syncProfileUpdated_nulls_shouldPassNullsThrough() {
        var event = new ProfileUpdatedEvent(5, null, null, null, null);

        syncService.syncProfileUpdated(event);

        verify(userProfileRepository).partialUpdate(5, null, null, null, null);
        verify(userProfileRepository).propagateProfilePicture(5, null);
        verify(userProfileCacheService).refreshProfile(5, null, null, null, null);
    }

    @Test
    void syncUserSoftDeleted_shouldMarkDeletedAndAnonymizeAndInvalidate() {
        var event = new UserSoftDeletedEvent(1);

        syncService.syncUserSoftDeleted(event);

        verify(userProfileRepository).markDeleted(1);
        verify(userProfileRepository).anonymizeAllEmbeds(1);
        verify(userProfileCacheService).invalidateProfile(1);
    }

    @Test
    void syncUserDeleted_shouldAnonymizeDeleteAndInvalidate() {
        var event = new UserDeletedEvent(1);

        syncService.syncUserDeleted(event);

        verify(userProfileRepository).anonymizeAllEmbeds(1);
        verify(userProfileRepository).deleteByUserId(1);
        verify(userProfileCacheService).invalidateProfile(1);
    }
}
