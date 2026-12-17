CREATE TABLE model_instructions (
    version INTEGER PRIMARY KEY,
    classification TEXT NOT NULL,
    search_terms TEXT NOT NULL,
    blocked_providers TEXT NOT NULL,
    changed_by TEXT NOT NULL,
    changed_at INTEGER NOT NULL
);
