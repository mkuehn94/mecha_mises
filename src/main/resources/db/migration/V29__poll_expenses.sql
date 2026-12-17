ALTER TABLE expense ADD COLUMN poll_id INTEGER REFERENCES poll_run(id) ON DELETE SET NULL;
CREATE INDEX expense_by_poll ON expense(poll_id, x_account_id);
