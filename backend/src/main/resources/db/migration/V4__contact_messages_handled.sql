-- V4: lets an admin mark a contact message as handled (replied to). NULL = still open.
ALTER TABLE contact_messages ADD COLUMN handled_at TIMESTAMPTZ;
