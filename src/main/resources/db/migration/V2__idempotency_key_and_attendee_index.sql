ALTER TABLE booking ADD COLUMN idempotency_key VARCHAR(100);
ALTER TABLE booking ADD COLUMN request_hash VARCHAR(64);
ALTER TABLE booking ADD CONSTRAINT uq_booking_idempotency_key UNIQUE (idempotency_key);

CREATE INDEX ix_booking_attendee_email ON booking_attendee (email);
