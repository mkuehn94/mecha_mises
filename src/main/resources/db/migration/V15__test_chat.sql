-- Test posts never share a queue with X posts.
CREATE TABLE test_chat (
    id TEXT PRIMARY KEY,
    owner TEXT NOT NULL,
    automatic INTEGER NOT NULL,
    created_at INTEGER NOT NULL
);
CREATE TABLE test_message (
    id TEXT PRIMARY KEY,
    chat_id TEXT NOT NULL REFERENCES test_chat(id) ON DELETE CASCADE,
    question TEXT NOT NULL,
    language TEXT NOT NULL,
    parent_id TEXT,
    started_at INTEGER NOT NULL,
    status TEXT NOT NULL CHECK(status IN ('running','pending','answered','ignored','failed','denied','review')),
    answer TEXT,
    reason TEXT
);
CREATE INDEX test_messages_by_chat ON test_message(chat_id, started_at);
CREATE TABLE test_source (
    message_id TEXT NOT NULL REFERENCES test_message(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    passage TEXT NOT NULL
);
CREATE TABLE test_step (
    id INTEGER PRIMARY KEY,
    message_id TEXT NOT NULL REFERENCES test_message(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    started_at INTEGER NOT NULL,
    duration_ms INTEGER,
    status TEXT NOT NULL
);
ALTER TABLE expense ADD COLUMN test_mention_id TEXT;
ALTER TABLE expense ADD COLUMN model TEXT;
CREATE INDEX expense_by_test ON expense(test_mention_id);
