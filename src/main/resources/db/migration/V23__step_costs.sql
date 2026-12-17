ALTER TABLE expense ADD COLUMN step_id INTEGER REFERENCES processing_step(id) ON DELETE SET NULL;
CREATE INDEX expense_by_step ON expense(step_id, x_account_id);
