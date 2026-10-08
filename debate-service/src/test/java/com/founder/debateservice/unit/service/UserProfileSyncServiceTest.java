package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.kafka.inbound.user.ProfileUpdatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserCreatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeletedEvent;
import com.founder.debateservice.kafka.inbound.user.UserDeactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserReactivatedEvent;
import com.founder.debateservice.kafka.inbound.user.UserUpdatedEvent;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import com.founder.debateservice.service.sync.user.UserProfileSyncService;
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
        when(userProfileRepository.updateByUserId(doc)).thenReturn(true);

        syncService.syncUserUpdated(event);

        verify(documentMapper).toUserProfileDocument(event);
        verify(userProfileRepository).updateByUserId(doc);
        verify(userProfileRepository).propagateUserUpdate(1, "John", "Doe", "johndoe");
        verify(userProfileCacheService).refreshProfile(1, "John", "Doe", "johndoe", null);
    }

    @Test
    void syncUserUpdated_missingProfile_shouldNotRestoreAnonymizedEmbeds() {
        var event = new UserUpdatedEvent(1, "a@b.com", "John", "Doe", "johndoe", true);
        var doc = UserProfileDocument.builder().userId(1).build();
        when(documentMapper.toUserProfileDocument(event)).thenReturn(doc);
        when(userProfileRepository.updateByUserId(doc)).thenReturn(false);

        syncService.syncUserUpdated(event);

        verify(userProfileRepository).updateByUserId(doc);
        verify(userProfileRepository, never()).propagateUserUpdate(any(), any(), any(), any());
        verifyNoInteractions(userProfileCacheService);
    }

    @Test
    void syncProfileUpdated_shouldPartialUpdateAndPropagatePicture() {
        var event = new ProfileUpdatedEvent(1, "bio", "edu", "pic-1", "NYC");

        when(userProfileRepository.partialUpdate(1, "bio", "edu", "pic-1", "NYC")).thenReturn(true);

        syncService.syncProfileUpdated(event);

        verify(userProfileRepository).partialUpdate(1, "bio", "edu", "pic-1", "NYC");
        verify(userProfileRepository).propagateProfilePicture(1, "pic-1");
        verify(userProfileCacheService).refreshProfile(1, null, null, null, "pic-1");
    }

    @Test
    void syncProfileUpdated_nulls_shouldPassNullsThrough() {
        var event = new ProfileUpdatedEvent(5, null, null, null, null);

        when(userProfileRepository.partialUpdate(5, null, null, null, null)).thenReturn(true);

        syncService.syncProfileUpdated(event);

        verify(userProfileRepository).partialUpdate(5, null, null, null, null);
        verify(userProfileRepository).propagateProfilePicture(5, null);
        verify(userProfileCacheService).refreshProfile(5, null, null, null, null);
    }

    @Test
    void syncUserDeactivated_shouldMarkDeactivatedAndAnonymizeAndInvalidate() {
        var event = new UserDeactivatedEvent(1);

        syncService.syncUserDeactivated(event);

        verify(userProfileRepository).markDeactivated(1);
        verify(userProfileRepository).anonymizeAllEmbeds(1);
        verify(userProfileCacheService).invalidateProfile(1);
    }

    @Test
    void syncUserReactivated_shouldRestoreProfileEmbedsAndCache() {
        var event = new UserReactivatedEvent(
                1, "john@test.com", "John", "Doe", "johndoe", true,
                "bio", "education", "pic-1", "Istanbul");
        when(userProfileRepository.restoreProfile(
                1, "john@test.com", "John", "Doe", "johndoe", true,
                "bio", "education", "pic-1", "Istanbul")).thenReturn(true);

        syncService.syncUserReactivated(event);

        verify(userProfileRepository).restoreProfile(
                1, "john@test.com", "John", "Doe", "johndoe", true,
                "bio", "education", "pic-1", "Istanbul");
        verify(userProfileRepository).restoreAllEmbeds(1, "John", "Doe", "johndoe", "pic-1");
        verify(userProfileCacheService).refreshProfile(1, "John", "Doe", "johndoe", "pic-1");
    }

    @Test
    void syncUserDeleted_shouldAnonymizeDeleteAndInvalidateCache() {
        var event = new UserDeletedEvent(1);

        syncService.syncUserDeleted(event);

        verify(userProfileRepository).anonymizeAllEmbeds(1);
        verify(userProfileRepository).deleteByUserId(1);
        verify(userProfileCacheService).invalidateProfile(1);
    }
}
