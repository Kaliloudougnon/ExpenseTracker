-- Remove the legacy single-profile check (H2 and PostgreSQL names).
ALTER TABLE user_profile DROP CONSTRAINT IF EXISTS CONSTRAINT_CE;
ALTER TABLE user_profile DROP CONSTRAINT IF EXISTS user_profile_id_check;
