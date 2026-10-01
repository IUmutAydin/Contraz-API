package com.founder.userservice.unit.service.social;

import com.founder.userservice.entity.outbox.EventType;
import com.founder.userservice.entity.social.BlockRelation;
import com.founder.userservice.entity.social.FollowRelation;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.entity.user.AccountStatus;
import com.founder.userservice.entity.profile.UserProfile;
import com.founder.userservice.exception.error.social.SocialException;
import com.founder.userservice.event.social.UserFollowedEvent;
import com.founder.userservice.kafka.outbox.OutboxHelper;
import com.founder.userservice.mapper.user.UserMapper;
import com.founder.userservice.repository.social.BlockRelationRepository;
import com.founder.userservice.repository.social.FollowRelationRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.social.SocialGraphService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SocialGraphServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private FollowRelationRepository followRelationRepository;
    @Mock private BlockRelationRepository blockRelationRepository;
    @Mock private OutboxHelper outboxHelper;
    @Mock private UserMapper userMapper;

    @InjectMocks private SocialGraphService socialGraphService;

    private User user(Integer id) {
        return User.builder().id(id).firstName("First").lastName("Last")
                .email(id + "@example.com").enabled(true).accountStatus(AccountStatus.ACTIVE)
                .accountLocked(false).build();
    }

    @Test
    void follow_newRelation_persistsAndPublishesEvent() {
        var requester = user(1);
        var target = user(2);
        when(userRepository.findById(1)).thenReturn(Optional.of(requester));
        when(userRepository.findById(2)).thenReturn(Optional.of(target));
        when(blockRelationRepository.existsActiveRelation(anyInt(), anyInt()))
                .thenReturn(false);
        when(followRelationRepository.findActiveRelation(1, 2)).thenReturn(Optional.empty());

        socialGraphService.follow(1, 2);

        verify(followRelationRepository).save(any(FollowRelation.class));
        verify(outboxHelper).saveOutbox(eq("1:2"), eq("social"), eq(EventType.USER_FOLLOWED), any());
    }

    @Test
    void follow_newRelation_eventContainsSourceSnapshot() {
        var requester = User.builder()
                .id(1)
                .firstName("Alice")
                .lastName("Source")
                .userName("alice")
                .email("1@example.com")
                .enabled(true)
                .accountStatus(AccountStatus.ACTIVE)
                .accountLocked(false)
                .profile(UserProfile.builder().profilePictureId("picture-1").build())
                .build();
        var target = user(2);
        when(userRepository.findById(1)).thenReturn(Optional.of(requester));
        when(userRepository.findById(2)).thenReturn(Optional.of(target));
        when(blockRelationRepository.existsActiveRelation(anyInt(), anyInt()))
                .thenReturn(false);
        when(followRelationRepository.findActiveRelation(1, 2)).thenReturn(Optional.empty());

        socialGraphService.follow(1, 2);

        var payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(outboxHelper).saveOutbox(
                eq("1:2"), eq("social"), eq(EventType.USER_FOLLOWED), payloadCaptor.capture());
        var event = (UserFollowedEvent) payloadCaptor.getValue();

        assertThat(event.sourceUserId()).isEqualTo(1);
        assertThat(event.targetUserId()).isEqualTo(2);
        assertThat(event.sourceFirstName()).isEqualTo("Alice");
        assertThat(event.sourceLastName()).isEqualTo("Source");
        assertThat(event.sourceUserName()).isEqualTo("alice");
        assertThat(event.sourceProfilePictureId()).isEqualTo("picture-1");
    }

    @Test
    void follow_existingRelation_isIdempotent() {
        var requester = user(1);
        var target = user(2);
        var relation = FollowRelation.builder().id(10).followerUser(requester).followedUser(target).build();
        when(userRepository.findById(2)).thenReturn(Optional.of(target));
        when(blockRelationRepository.existsActiveRelation(anyInt(), anyInt()))
                .thenReturn(false);
        when(followRelationRepository.findActiveRelation(1, 2)).thenReturn(Optional.of(relation));

        socialGraphService.follow(1, 2);

        verify(followRelationRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }

    @Test
    void follow_self_throwsDomainException() {
        assertThatThrownBy(() -> socialGraphService.follow(1, 1))
                .isInstanceOf(SocialException.class);
        verifyNoInteractions(userRepository, followRelationRepository, blockRelationRepository, outboxHelper);
    }

    @Test
    void block_existingFollow_marksFollowDeletedAndPublishesEvents() {
        var requester = user(1);
        var target = user(2);
        var block = BlockRelation.builder().blockerUser(requester).blockedUser(target).build();
        var follow = FollowRelation.builder().id(20).followerUser(requester).followedUser(target).build();
        when(userRepository.findById(2)).thenReturn(Optional.of(target));
        when(userRepository.findById(1)).thenReturn(Optional.of(requester));
        when(blockRelationRepository.findActiveRelation(1, 2)).thenReturn(Optional.empty());
        when(followRelationRepository.findActiveRelation(1, 2))
                .thenReturn(Optional.of(follow));
        when(followRelationRepository.findActiveRelation(2, 1))
                .thenReturn(Optional.empty());

        socialGraphService.block(1, 2);

        verify(followRelationRepository).delete(follow);
        verify(blockRelationRepository).save(any(BlockRelation.class));
        verify(outboxHelper).saveOutbox(eq("1:2"), eq("social"), eq(EventType.USER_BLOCKED), any());
        verify(outboxHelper).saveOutbox(eq("1:2"), eq("social"), eq(EventType.USER_UNFOLLOWED), any());
    }

    @Test
    void follow_blockedRelation_throwsDomainException() {
        var target = user(2);
        when(userRepository.findById(2)).thenReturn(Optional.of(target));
        when(blockRelationRepository.existsActiveRelation(1, 2)).thenReturn(true);

        assertThatThrownBy(() -> socialGraphService.follow(1, 2))
                .isInstanceOf(SocialException.class);

        verify(followRelationRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }

    @Test
    void unfollow_existingRelation_deletesAndPublishesEvent() {
        var relation = FollowRelation.builder().id(10).followerUser(user(1)).followedUser(user(2)).build();
        when(followRelationRepository.findActiveRelation(1, 2)).thenReturn(Optional.of(relation));

        socialGraphService.unfollow(1, 2);

        verify(followRelationRepository).delete(relation);
        verify(outboxHelper).saveOutbox(eq("1:2"), eq("social"), eq(EventType.USER_UNFOLLOWED), any());
    }

    @Test
    void unblock_existingRelation_deletesAndPublishesEvent() {
        var relation = BlockRelation.builder().id(10).blockerUser(user(1)).blockedUser(user(2)).build();
        when(blockRelationRepository.findActiveRelation(1, 2)).thenReturn(Optional.of(relation));

        socialGraphService.unblock(1, 2);

        verify(blockRelationRepository).delete(relation);
        verify(outboxHelper).saveOutbox(eq("1:2"), eq("social"), eq(EventType.USER_UNBLOCKED), any());
    }

    @Test
    void block_existingRelation_isIdempotent() {
        var requester = user(1);
        var target = user(2);
        var relation = BlockRelation.builder().id(10).blockerUser(requester).blockedUser(target).build();
        when(userRepository.findById(2)).thenReturn(Optional.of(target));
        when(blockRelationRepository.findActiveRelation(1, 2)).thenReturn(Optional.of(relation));

        socialGraphService.block(1, 2);

        verify(blockRelationRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }

    @Test
    void removeFollower_existingRelation_deletesRelationAndPublishesEvent() {
        var relation = FollowRelation.builder().id(10).followerUser(user(2)).followedUser(user(1)).build();
        when(followRelationRepository.findActiveRelation(2, 1)).thenReturn(Optional.of(relation));

        socialGraphService.removeFollower(1, 2);

        verify(followRelationRepository).delete(relation);
        verify(outboxHelper).saveOutbox(eq("1:2"), eq("social"), eq(EventType.USER_UNFOLLOWED), any());
    }

    @Test
    void removeFollower_missingRelation_isIdempotent() {
        when(followRelationRepository.findActiveRelation(2, 1)).thenReturn(Optional.empty());

        socialGraphService.removeFollower(1, 2);

        verify(followRelationRepository, never()).delete(any());
        verifyNoInteractions(outboxHelper);
    }

    @Test
    void removeFollower_self_throwsDomainException() {
        assertThatThrownBy(() -> socialGraphService.removeFollower(1, 1))
                .isInstanceOf(SocialException.class);
        verifyNoInteractions(followRelationRepository, outboxHelper);
    }

    @Test
    void getFollowing_mapsFollowingUsersToPublicResponses() {
        var following = user(2);
        var response = com.founder.userservice.dto.response.user.UserSearchResponse.builder()
                .userId(2).userName("user2").firstName("First").lastName("Last").build();
        when(followRelationRepository.findFollowingUsers(eq(1), eq(AccountStatus.ACTIVE), any()))
                .thenReturn(new PageImpl<>(java.util.List.of(following)));
        when(userMapper.toSearchResponse(following)).thenReturn(response);

        var result = socialGraphService.getFollowing(1, PageRequest.of(0, 20));

        org.assertj.core.api.Assertions.assertThat(result.getContent()).containsExactly(response);
        verify(userMapper).toSearchResponse(following);
    }
}
