-- V3: messages sent from the website's Contact page.
CREATE TABLE contact_messages (
    id          BIGSERIAL    PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    phone       VARCHAR(30),
    email       VARCHAR(254),
    message     TEXT         NOT NULL,
    -- Set when the sender was signed in; kept (as NULL) if the account is deleted later.
    user_id     BIGINT       REFERENCES users (id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT contact_messages_reachable CHECK (phone IS NOT NULL OR email IS NOT NULL),
    CONSTRAINT contact_messages_length CHECK (char_length(message) <= 2000)
);

CREATE INDEX contact_messages_created_at_idx ON contact_messages (created_at DESC);
