ALTER TABLE account_user
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';

UPDATE account_user
SET role = 'LEGACY'
WHERE id = 1 AND email = 'legacy-data@invalid.invalid';
