CREATE TABLE model_assignment (
    version INTEGER PRIMARY KEY,
    classification TEXT NOT NULL,
    search_terms TEXT NOT NULL,
    reply TEXT NOT NULL,
    review TEXT NOT NULL,
    changed_by TEXT NOT NULL,
    changed_at INTEGER NOT NULL
);
