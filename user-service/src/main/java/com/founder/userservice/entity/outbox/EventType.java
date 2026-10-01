package com.founder.userservice.entity.outbox;

import com.founder.userservice.event.club.ClubCreatedEvent;
import com.founder.userservice.event.club.ClubDeletedEvent;
import com.founder.userservice.event.club.ClubMemberAcceptedEvent;
import com.founder.userservice.event.club.ClubMemberDeclinedEvent;
import com.founder.userservice.event.club.ClubMemberInvitedEvent;
import com.founder.userservice.event.club.ClubMemberJoinedEvent;
import com.founder.userservice.event.club.ClubMemberJoinRequestedEvent;
import com.founder.userservice.event.club.ClubMemberKickedEvent;
import com.founder.userservice.event.club.ClubMemberLeftEvent;
import com.founder.userservice.event.club.ClubMemberModeratorAssignedEvent;
import com.founder.userservice.event.club.ClubMemberModeratorRemovedEvent;
import com.founder.userservice.event.club.ClubMemberUnkickedEvent;
import com.founder.userservice.event.club.ClubUpdatedEvent;
import com.founder.userservice.event.profile.ProfileUpdatedEvent;
import com.founder.userservice.event.social.UserBlockedEvent;
import com.founder.userservice.event.social.UserFollowedEvent;
import com.founder.userservice.event.social.UserUnblockedEvent;
import com.founder.userservice.event.social.UserUnfollowedEvent;
import com.founder.userservice.event.user.UserCreatedEvent;
import com.founder.userservice.event.user.UserDeletedEvent;
import com.founder.userservice.event.user.UserDeactivatedEvent;
import com.founder.userservice.event.user.UserReactivatedEvent;
import com.founder.userservice.event.user.UserUpdatedEvent;
import com.founder.userservice.event.moderation.ClubBannerRemovalRequestedEvent;
import com.founder.userservice.event.moderation.DebateContentRemovalRequestedEvent;
import com.founder.userservice.event.moderation.ModerationUserActionAppliedEvent;
import com.founder.userservice.event.moderation.ProfilePictureRemovalRequestedEvent;

public enum EventType {

    USER_CREATED(UserCreatedEvent.class),
    USER_UPDATED(UserUpdatedEvent.class),
    PROFILE_UPDATED(ProfileUpdatedEvent.class),
    USER_DEACTIVATED(UserDeactivatedEvent.class),
    USER_REACTIVATED(UserReactivatedEvent.class),
    USER_DELETED(UserDeletedEvent.class),
    USER_FOLLOWED(UserFollowedEvent.class),
    USER_UNFOLLOWED(UserUnfollowedEvent.class),
    USER_BLOCKED(UserBlockedEvent.class),
    USER_UNBLOCKED(UserUnblockedEvent.class),
    CLUB_CREATED(ClubCreatedEvent.class),
    CLUB_UPDATED(ClubUpdatedEvent.class),
    CLUB_DELETED(ClubDeletedEvent.class),
    CLUB_MEMBER_JOINED(ClubMemberJoinedEvent.class),
    CLUB_MEMBER_INVITED(ClubMemberInvitedEvent.class),
    CLUB_MEMBER_ACCEPTED(ClubMemberAcceptedEvent.class),
    CLUB_MEMBER_DECLINED(ClubMemberDeclinedEvent.class),
    CLUB_MEMBER_LEFT(ClubMemberLeftEvent.class),
    CLUB_MEMBER_KICKED(ClubMemberKickedEvent.class),
    CLUB_MEMBER_UNKICKED(ClubMemberUnkickedEvent.class),
    CLUB_MEMBER_JOIN_REQUESTED(ClubMemberJoinRequestedEvent.class),
    CLUB_MEMBER_MODERATOR_ASSIGNED(ClubMemberModeratorAssignedEvent.class),
    CLUB_MEMBER_MODERATOR_REMOVED(ClubMemberModeratorRemovedEvent.class),
    MODERATION_DEBATE_CONTENT_REMOVAL_REQUESTED(DebateContentRemovalRequestedEvent.class),
    MODERATION_PROFILE_PICTURE_REMOVAL_REQUESTED(ProfilePictureRemovalRequestedEvent.class),
    MODERATION_CLUB_BANNER_REMOVAL_REQUESTED(ClubBannerRemovalRequestedEvent.class),
    MODERATION_USER_ACTION_APPLIED(ModerationUserActionAppliedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
