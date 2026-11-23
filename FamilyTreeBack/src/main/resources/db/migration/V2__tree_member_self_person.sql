ALTER TABLE tree_member ADD COLUMN self_person_id BIGINT NULL;
ALTER TABLE tree_member ADD CONSTRAINT fk_member_self FOREIGN KEY (self_person_id) REFERENCES person (id) ON DELETE SET NULL;
