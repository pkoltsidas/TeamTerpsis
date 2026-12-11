-- Μετατροπή των ids από αριθμούς σε κείμενο 12 χαρακτήρων (αρχικά πίνακα + 10 ψηφία).
-- Τρέχει ΜΙΑ φορά, με το backend ΣΤΑΜΑΤΗΜΕΝΟ:
--   psql -h localhost -U teamapp -d teamapp -f db/2026-12-11-string-ids.sql
--
-- - Οι χρήστες κρατιούνται: παίρνουν νέο id US + 10 τυχαία ψηφία (και οι φωτογραφίες τους ακολουθούν).
-- - Οι πίνακες αγώνων/ομάδων/παικτών/ανακοινώσεων σβήνονται ΜΟΝΟ αν είναι άδειοι·
--   το backend τους ξαναφτιάχνει στην εκκίνηση με τη νέα μορφή.
-- - Το team_profile («Η Ομάδα») δεν αλλάζει.
-- Όλα γίνονται σε ένα transaction: αν κάτι αποτύχει, δεν αλλάζει τίποτα.

BEGIN;

DO $$
DECLARE
    t text;
    n bigint;
BEGIN
    FOREACH t IN ARRAY ARRAY['lineup_entries', 'match_events', 'matches', 'players', 'teams', 'announcements'] LOOP
        IF to_regclass(t) IS NOT NULL THEN
            EXECUTE format('SELECT count(*) FROM %I', t) INTO n;
            IF n > 0 THEN
                RAISE EXCEPTION 'Ο πίνακας % έχει % γραμμές: η μετατροπή σταματά για να μη χαθούν δεδομένα', t, n;
            END IF;
        END IF;
    END LOOP;
END $$;

-- Άδειοι πίνακες: τους ξαναφτιάχνει το backend.
DROP TABLE IF EXISTS lineup_entries, match_events, matches, players, teams, announcements;

-- Χρήστες: αριθμός → κείμενο, μετά νέο τυχαίο id.
ALTER TABLE app_users ALTER COLUMN id DROP IDENTITY IF EXISTS;
ALTER TABLE app_users ALTER COLUMN id TYPE varchar(12) USING id::text;
ALTER TABLE user_avatars ALTER COLUMN user_id TYPE varchar(12) USING user_id::text;

CREATE TEMP TABLE id_map ON COMMIT DROP AS
SELECT id AS old_id, 'US' || lpad((floor(random() * 10000000000))::bigint::text, 10, '0') AS new_id
FROM app_users;

UPDATE user_avatars a SET user_id = m.new_id FROM id_map m WHERE a.user_id = m.old_id;
UPDATE app_users u SET id = m.new_id FROM id_map m WHERE u.id = m.old_id;

SELECT id, email, role FROM app_users ORDER BY role, email;

COMMIT;
