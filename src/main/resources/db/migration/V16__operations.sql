CREATE TABLE operations (
 version INTEGER PRIMARY KEY,
 account TEXT NOT NULL,
 polling INTEGER NOT NULL,
 stopped INTEGER NOT NULL,
 automatic INTEGER NOT NULL,
 interval_seconds INTEGER NOT NULL,
 max_pause_seconds INTEGER NOT NULL,
 page_size INTEGER NOT NULL,
 pages_per_round INTEGER NOT NULL,
 max_age_hours INTEGER NOT NULL,
 check_pages INTEGER NOT NULL,
 actor TEXT NOT NULL,
 changed_at INTEGER NOT NULL
);
CREATE INDEX operations_account ON operations(account,version);
ALTER TABLE polling_state ADD COLUMN page_size INTEGER;
ALTER TABLE polling_state ADD COLUMN lower_bound TEXT;
CREATE TABLE opt_out (
 x_account_id TEXT NOT NULL,
 author_id TEXT NOT NULL,
 requested_at INTEGER NOT NULL,
 PRIMARY KEY (x_account_id,author_id)
);
