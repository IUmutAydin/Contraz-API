package com.founder.debateapp.entity.outbox;

import com.founder.debateapp.event.*;

public enum EventType {

    DEBATE_CREATED(DebateCreatedEvent.class),
    DEBATE_UPDATED(DebateUpdatedEvent.class),
    DEBATE_STARTED(DebateStartedEvent.class),
    DEBATE_COMPLETED(DebateCompletedEvent.class),
    DEBATE_CANCELLED(DebateCancelledEvent.class),
    DEBATE_DELETED(DebateDeletedEvent.class),
    DEBATE_DEPLETED(DebateDepletedEvent.class),

    PARTICIPANT_JOINED(ParticipantJoinedEvent.class),
    PARTICIPANT_INVITED(ParticipantInvitedEvent.class),
    PARTICIPANT_ACCEPTED(ParticipantAcceptedEvent.class),
    PARTICIPANT_DECLINED(ParticipantDeclinedEvent.class),
    PARTICIPANT_LEFT(ParticipantLeftEvent.class),
    PARTICIPANT_KICKED(ParticipantKickedEvent.class),
    PARTICIPANT_UNKICKED(ParticipantUnkickedEvent.class),
    PARTICIPANT_JOIN_REQUESTED(ParticipantJoinRequestedEvent.class),
    PARTICIPANT_MODERATOR_ASSIGNED(ParticipantModeratorAssignedEvent.class),
    PARTICIPANT_MODERATOR_REMOVED(ParticipantModeratorRemovedEvent.class),
    PARTICIPANT_SIDE_CHANGED(ParticipantSideChangedEvent.class),

    VOTE_CAST(VoteCastEvent.class),
    VOTE_OPENED(VoteOpenedEvent.class),
    VOTE_CLOSED(VoteClosedEvent.class),

    ARGUMENT_ADDED(ArgumentAddedEvent.class),
    ARGUMENT_UPDATED(ArgumentUpdatedEvent.class),

    REACTION_ADDED(ReactionAddedEvent.class),

    CHAT_MESSAGE_SENT(ChatMessageSentEvent.class),
    CHAT_MESSAGE_EDITED(ChatMessageEditedEvent.class),
    CHAT_MESSAGE_DELETED(ChatMessageDeletedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
