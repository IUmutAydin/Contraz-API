-- V8: Remove MODERATOR from participant_side enum
ALTER TYPE participant_side RENAME TO participant_side_old;
CREATE TYPE participant_side AS ENUM ('FOR', 'AGAINST', 'OBSERVER');

ALTER TABLE debate_participants ALTER COLUMN side TYPE participant_side USING side::text::participant_side;
ALTER TABLE votes ALTER COLUMN side TYPE participant_side USING side::text::participant_side;
ALTER TABLE debate_outcomes ALTER COLUMN winning_side TYPE participant_side USING winning_side::text::participant_side;

DROP TYPE participant_side_old;