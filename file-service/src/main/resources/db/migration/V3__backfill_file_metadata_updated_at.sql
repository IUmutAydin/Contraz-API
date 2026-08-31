UPDATE profile_picture_metadata
SET updated_at = created_at
WHERE updated_at IS NULL;

UPDATE club_banner_metadata
SET updated_at = created_at
WHERE updated_at IS NULL;
