CREATE TABLE spending_plan (
 version INTEGER PRIMARY KEY,
 drafts_hour INTEGER NOT NULL, drafts_day INTEGER NOT NULL, author_day INTEGER NOT NULL,
 cooldown INTEGER NOT NULL, pending INTEGER NOT NULL,
 model_budget TEXT NOT NULL, x_budget TEXT NOT NULL, model_reserve TEXT NOT NULL,
 own_read TEXT NOT NULL, other_post TEXT NOT NULL, reply TEXT NOT NULL,
 changed_by TEXT NOT NULL, changed_at INTEGER NOT NULL
);
