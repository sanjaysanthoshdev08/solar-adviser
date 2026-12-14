-- V2: "Remember me". A persistent session keeps its cookie after the browser closes;
-- a non-persistent one uses a browser-session cookie. Existing sessions stay persistent.
ALTER TABLE refresh_tokens ADD COLUMN persistent BOOLEAN NOT NULL DEFAULT TRUE;
