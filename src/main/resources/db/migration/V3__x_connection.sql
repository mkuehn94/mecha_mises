-- The account on X the bot is connected to. The fixed id allows only one row.
CREATE TABLE x_connection (
    id                      INTEGER PRIMARY KEY CHECK (id = 1),
    account_id              TEXT    NOT NULL,
    username                TEXT    NOT NULL,
    encrypted_access_token  TEXT    NOT NULL,
    encrypted_refresh_token TEXT    NOT NULL,
    expires_at              INTEGER NOT NULL
);
