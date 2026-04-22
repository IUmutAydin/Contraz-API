INSERT INTO role (name, created_at, deleted) VALUES ('USER', NOW(), false)
ON CONFLICT (name) DO NOTHING;
