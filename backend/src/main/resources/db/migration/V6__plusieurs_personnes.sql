-- Un evenement peut concerner plusieurs personnes (ex: Papa + sa fille).
-- Aucune ligne pour un evenement = "toute la famille", comme person_id NULL avant.
CREATE TABLE event_person (
    event_id BIGINT NOT NULL REFERENCES event (id) ON DELETE CASCADE,
    person_id BIGINT NOT NULL REFERENCES person (id) ON DELETE CASCADE,
    PRIMARY KEY (event_id, person_id)
);

-- Reprise de l'existant : chaque evenement a une personne garde cette personne.
INSERT INTO event_person (event_id, person_id)
SELECT id, person_id FROM event WHERE person_id IS NOT NULL;

-- Supprime aussi l'index idx_event_person, qui portait sur cette colonne.
ALTER TABLE event DROP COLUMN person_id;

CREATE INDEX idx_event_person_person ON event_person (person_id);
