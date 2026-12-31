-- Email and password login is gone. Nobody ever checked those emails, so these accounts lose admin rights and
-- open sessions. The owner gets the account back by signing in with the same email at Google.
UPDATE users SET role = 'USER', subject = gen_random_uuid()::text WHERE password_hash IS NOT NULL;

ALTER TABLE users DROP COLUMN password_hash;
ALTER TABLE users DROP COLUMN local_email;
