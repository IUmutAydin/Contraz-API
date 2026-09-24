package com.founder.notificationservice.entity.outbox;

import com.founder.notificationservice.event.club.ClubMemberAcceptedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberDeclinedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberInvitedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberKickedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.debate.DebateCancelledNotificationEvent;
import com.founder.notificationservice.event.debate.DebateCompletedNotificationEvent;
import com.founder.notificationservice.event.debate.DebateDepletedNotificationEvent;
import com.founder.notificationservice.event.debate.DebateStartedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantAcceptedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantDeclinedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantInvitedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantKickedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantSideChangedNotificationEvent;
import com.founder.notificationservice.event.social.UserFollowedNotificationEvent;
import com.founder.notificationservice.event.moderation.ModerationNotificationEvent;

public enum EventType {
    DEBATE_STARTED(DebateStartedNotificationEvent.class),
    DEBATE_COMPLETED(DebateCompletedNotificationEvent.class),
    DEBATE_CANCELLED(DebateCancelledNotificationEvent.class),
    DEBATE_DEPLETED(DebateDepletedNotificationEvent.class),
    PARTICIPANT_INVITED(ParticipantInvitedNotificationEvent.class),
    PARTICIPANT_ACCEPTED(ParticipantAcceptedNotificationEvent.class),
    PARTICIPANT_JOIN_REQUESTED(ParticipantJoinRequestedNotificationEvent.class),
    PARTICIPANT_DECLINED(ParticipantDeclinedNotificationEvent.class),
    PARTICIPANT_KICKED(ParticipantKickedNotificationEvent.class),
    PARTICIPANT_MODERATOR_ASSIGNED(ParticipantModeratorAssignedNotificationEvent.class),
    PARTICIPANT_MODERATOR_REMOVED(ParticipantModeratorRemovedNotificationEvent.class),
    PARTICIPANT_SIDE_CHANGED(ParticipantSideChangedNotificationEvent.class),
    CLUB_MEMBER_INVITED(ClubMemberInvitedNotificationEvent.class),
    CLUB_MEMBER_ACCEPTED(ClubMemberAcceptedNotificationEvent.class),
    CLUB_MEMBER_JOIN_REQUESTED(ClubMemberJoinRequestedNotificationEvent.class),
    CLUB_MEMBER_DECLINED(ClubMemberDeclinedNotificationEvent.class),
    CLUB_MEMBER_KICKED(ClubMemberKickedNotificationEvent.class),
    CLUB_MEMBER_MODERATOR_ASSIGNED(ClubMemberModeratorAssignedNotificationEvent.class),
    CLUB_MEMBER_MODERATOR_REMOVED(ClubMemberModeratorRemovedNotificationEvent.class),
    USER_FOLLOWED(UserFollowedNotificationEvent.class),
    MODERATION_NOTIFICATION(ModerationNotificationEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
