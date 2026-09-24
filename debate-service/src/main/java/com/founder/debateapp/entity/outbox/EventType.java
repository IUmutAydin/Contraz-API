package com.founder.debateapp.entity.outbox;

import com.founder.debateapp.event.argument.ArgumentAddedEvent;
import com.founder.debateapp.event.argument.ArgumentUpdatedEvent;
import com.founder.debateapp.event.chat.ChatMessageDeletedEvent;
import com.founder.debateapp.event.chat.ChatMessageEditedEvent;
import com.founder.debateapp.event.chat.ChatMessageSentEvent;
import com.founder.debateapp.event.debate.DebateCancelledEvent;
import com.founder.debateapp.event.debate.DebateCompletedEvent;
import com.founder.debateapp.event.debate.DebateCreatedEvent;
import com.founder.debateapp.event.debate.DebateDeletedEvent;
import com.founder.debateapp.event.debate.DebateDepletedEvent;
import com.founder.debateapp.event.debate.DebateStartedEvent;
import com.founder.debateapp.event.debate.DebateUpdatedEvent;
import com.founder.debateapp.event.participant.ParticipantAcceptedEvent;
import com.founder.debateapp.event.participant.ParticipantDeclinedEvent;
import com.founder.debateapp.event.participant.ParticipantInvitedEvent;
import com.founder.debateapp.event.participant.ParticipantJoinedEvent;
import com.founder.debateapp.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateapp.event.participant.ParticipantKickedEvent;
import com.founder.debateapp.event.participant.ParticipantLeftEvent;
import com.founder.debateapp.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateapp.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateapp.event.participant.ParticipantSideChangedEvent;
import com.founder.debateapp.event.participant.ParticipantUnkickedEvent;
import com.founder.debateapp.event.reaction.ReactionAddedEvent;
import com.founder.debateapp.event.vote.VoteCastEvent;
import com.founder.debateapp.event.vote.VoteClosedEvent;
import com.founder.debateapp.event.vote.VoteOpenedEvent;
import com.founder.debateapp.event.vote.MvpVoteCastEvent;
import com.founder.debateapp.event.moderation.ModerationReportCreatedEvent;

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
    MVP_VOTE_CAST(MvpVoteCastEvent.class),

    ARGUMENT_ADDED(ArgumentAddedEvent.class),
    ARGUMENT_UPDATED(ArgumentUpdatedEvent.class),

    REACTION_ADDED(ReactionAddedEvent.class),

    CHAT_MESSAGE_SENT(ChatMessageSentEvent.class),
    CHAT_MESSAGE_EDITED(ChatMessageEditedEvent.class),
    CHAT_MESSAGE_DELETED(ChatMessageDeletedEvent.class),

    MODERATION_REPORT_CREATED(ModerationReportCreatedEvent.class);

    private final Class<?> eventClass;

    EventType(Class<?> eventClass) {
        this.eventClass = eventClass;
    }

    public Class<?> getEventClass() {
        return eventClass;
    }
}
