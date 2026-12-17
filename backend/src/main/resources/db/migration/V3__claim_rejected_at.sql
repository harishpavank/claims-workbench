-- Time of the claim's latest rejection, used by the evidence rule for reopening (DESIGN.md section 4).
ALTER TABLE claim ADD COLUMN rejected_at TIMESTAMP WITH TIME ZONE;

-- A rejected claim's estimate cannot change (CLAIM_CLOSED), so updated_at is still its rejection time.
UPDATE claim SET rejected_at = updated_at WHERE status = 'REJECTED';
