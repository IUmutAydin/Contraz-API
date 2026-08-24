package com.founder.notificationservice.entity.outbox;

import com.founder.notificationservice.event.*;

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
    USER_FOLLOWED(UserFollowedNotificationEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
