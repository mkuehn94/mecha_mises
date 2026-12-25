-- A browser that signed in stays signed in until it has not been used for a week. Only a digest of its token is kept.
CREATE TABLE remembered_login (
    digest TEXT PRIMARY KEY,
    username TEXT NOT NULL,
    expires_at INTEGER NOT NULL
);
