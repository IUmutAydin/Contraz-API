ALTER TABLE file_metadata ALTER COLUMN created_at TYPE TIMESTAMPTZ;
ALTER TABLE file_metadata ALTER COLUMN updated_at TYPE TIMESTAMPTZ;
ALTER TABLE file_metadata ALTER COLUMN expires_at TYPE TIMESTAMPTZ;
ALTER TABLE outbox_events ALTER COLUMN created_at TYPE TIMESTAMPTZ;
ALTER TABLE profile_picture_metadata ALTER COLUMN created_at TYPE TIMESTAMPTZ;
ALTER TABLE profile_picture_metadata ALTER COLUMN updated_at TYPE TIMESTAMPTZ;
ALTER TABLE profile_picture_metadata ALTER COLUMN expires_at TYPE TIMESTAMPTZ;
