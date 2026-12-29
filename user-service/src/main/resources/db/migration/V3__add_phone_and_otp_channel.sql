ALTER TABLE users
    ADD COLUMN phone_number VARCHAR(20),
    ADD COLUMN phone_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN preferred_otp_channel VARCHAR(20) NOT NULL DEFAULT 'EMAIL';

CREATE UNIQUE INDEX uq_users_phone_active
    ON users (phone_number)
    WHERE deleted_at IS NULL AND phone_number IS NOT NULL;
