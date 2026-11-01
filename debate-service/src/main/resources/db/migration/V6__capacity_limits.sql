ALTER TABLE debates ADD COLUMN max_debaters INTEGER NOT NULL DEFAULT 20;
UPDATE debates SET max_debaters = LEAST(max_participants, 20);
UPDATE debates SET max_participants = 200;
ALTER TABLE debates ALTER COLUMN max_participants SET DEFAULT 200;
