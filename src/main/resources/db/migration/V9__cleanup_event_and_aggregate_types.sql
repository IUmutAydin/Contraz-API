-- V9: Clean up unused event_type and aggregate_type values, add PARTICIPANT_DECLINED

-- Delete any outbox events referencing types we're about to remove (should be 0 rows)
DELETE FROM debate_outbox_events WHERE event_type IN (
    'PARTICIPANT_REJOINED', 'RESULT_DECIDED',
    'ARGUMENT_ADDED', 'ARGUMENT_UPDATED', 'REACTION_ADDED',
    'CHAT_MESSAGE_SENT', 'CHAT_MESSAGE_EDITED', 'CHAT_MESSAGE_DELETED'
);
DELETE FROM debate_outbox_events WHERE aggregate_type IN ('RESULT', 'ARGUMENT', 'REACTION', 'CHAT');

-- Drop foreign key constraints if any (outbox uses enum types directly)
-- Recreate event_type enum with only used values + PARTICIPANT_DECLINED
ALTER TYPE event_type RENAME TO event_type_old;

CREATE TYPE event_type AS ENUM (
    'USER_CREATED', 'USER_UPDATED', 'USER_SOFT_DELETED', 'USER_DELETED',
    'PROFILE_CREATED', 'PROFILE_UPDATED',
    'DEBATE_CREATED', 'DEBATE_UPDATED', 'DEBATE_STARTED', 'DEBATE_COMPLETED', 'DEBATE_CANCELLED', 'DEBATE_DELETED',
    'PARTICIPANT_JOINED', 'PARTICIPANT_INVITED', 'PARTICIPANT_ACCEPTED', 'PARTICIPANT_DECLINED',
    'PARTICIPANT_LEFT', 'PARTICIPANT_KICKED', 'PARTICIPANT_JOIN_REQUESTED',
    'PARTICIPANT_MODERATOR_ASSIGNED', 'PARTICIPANT_MODERATOR_REMOVED',
    'PARTICIPANT_SIDE_CHANGED',
    'VOTE_CAST'
);

ALTER TABLE debate_outbox_events ALTER COLUMN event_type TYPE event_type USING event_type::text::event_type;

DROP TYPE event_type_old;

-- Recreate aggregate_type enum with only used values
ALTER TYPE aggregate_type RENAME TO aggregate_type_old;

CREATE TYPE aggregate_type AS ENUM (
    'USER', 'PROFILE', 'DEBATE', 'PARTICIPANT', 'VOTE'
);

ALTER TABLE debate_outbox_events ALTER COLUMN aggregate_type TYPE aggregate_type USING aggregate_type::text::aggregate_type;

DROP TYPE aggregate_type_old;