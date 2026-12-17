-- =====================================================================
-- Tests des règles métier (03_rules.sql), avec des données fictives.
-- Tout est annulé à la fin. Le script s'arrête à la première erreur ;
-- sinon il affiche « TESTS OK ». Il passe sur une base vide ou remplie.
-- =====================================================================
\set ON_ERROR_STOP on
\set QUIET on
\pset tuples_only on
BEGIN;

-- Clé de test, sans valeur.
SELECT set_config('app.encryption_key', 'cle-de-test-sans-valeur-0123456789', true) \g /dev/null

-- Vérifie qu'une requête échoue avec le code attendu.
CREATE FUNCTION pg_temp.expect_error(p_label TEXT, p_state TEXT, p_sql TEXT) RETURNS VOID
LANGUAGE plpgsql AS $$
BEGIN
    BEGIN
        EXECUTE p_sql;
    EXCEPTION WHEN OTHERS THEN
        IF SQLSTATE <> p_state THEN
            RAISE EXCEPTION 'ECHEC % : code % au lieu de % (%)', p_label, SQLSTATE, p_state, SQLERRM;
        END IF;
        RETURN;
    END;
    RAISE EXCEPTION 'ECHEC % : la requête aurait dû être refusée', p_label;
END $$;

-- Utilisatrice de test : accord santé refusé, accord enquête donné.
CREATE FUNCTION pg_temp.uid() RETURNS UUID
LANGUAGE sql STABLE AS $$ SELECT public.find_login('+21600000001') $$;

GRANT EXECUTE ON FUNCTION pg_temp.expect_error(TEXT, TEXT, TEXT), pg_temp.uid() TO chifaa_app;

-- Données de départ, créées par l'administrateur.
INSERT INTO staff (staff_id, login, password_hash, role) VALUES
    ('ZZ-98', 'test-relecteur', 'hash-fictif', 'Clinical reviewer'),
    ('ZZ-99', 'test-referent',  'hash-fictif', 'Safety reviewer');
INSERT INTO game_modules (module_id, title, topic) VALUES ('GM-99', 'Module fictif', 'Test');
INSERT INTO organisations (org_id, org_name, service_type, governorate, verified_date) VALUES
    ('ORG-998', 'Service fictif récent', 'Legal', 'TN-11', CURRENT_DATE),
    ('ORG-999', 'Service fictif ancien', 'Legal', 'TN-11', CURRENT_DATE - 400);
SELECT register_user('+21600000001', 'Test', '40–49', 'TN-51', 'French',
                     true, true, false, true, 'v0.1') \g /dev/null

-- 1. Structure : 21 tables, 25 clés étrangères et leurs règles de suppression.
DO $$ BEGIN
    ASSERT (SELECT count(*) FROM information_schema.tables
            WHERE table_schema = 'public' AND table_type = 'BASE TABLE') = 21, 'tables';
    ASSERT (SELECT count(*) FROM information_schema.table_constraints
            WHERE constraint_schema = 'public' AND constraint_type = 'FOREIGN KEY') = 25,
           'clés étrangères';
    ASSERT (SELECT string_agg(delete_rule || '=' || n, ',' ORDER BY delete_rule)
            FROM (SELECT delete_rule, count(*) AS n
                  FROM information_schema.referential_constraints
                  WHERE constraint_schema = 'public' GROUP BY 1) t)
         = 'CASCADE=12,RESTRICT=6,SET NULL=7', 'règles de suppression';
    ASSERT (SELECT count(*) FROM pg_class c
            WHERE relnamespace = 'public'::REGNAMESPACE AND relkind = 'r'
              AND obj_description(oid, 'pg_class') IS NULL) = 0, 'table sans commentaire';
END $$;

-- ---------------------------------------------------------------------
-- 2. Santé : refus, autorisation, retrait (avec les droits de l'application)
-- ---------------------------------------------------------------------
SET LOCAL ROLE chifaa_app;

SELECT pg_temp.expect_error(label, '42501', query) FROM (VALUES
    ('parcours sans accord',  'SELECT * FROM get_health_profile(pg_temp.uid())'),
    ('bilans sans accord',    'SELECT * FROM get_checkins(pg_temp.uid())'),
    ('écriture sans accord',  $q$SELECT save_health_profile(pg_temp.uid(), 'Breast', NULL, NULL, NULL, NULL, NULL, NULL)$q$),
    ('bilan sans accord',     $q$SELECT add_checkin(pg_temp.uid(), CURRENT_DATE, '{Pain}')$q$),
    ('compte inconnu',        'SELECT * FROM get_health_profile(gen_random_uuid())'),
    ('compte absent',         'SELECT * FROM get_health_profile(NULL)'),
    ('table health_profiles', 'SELECT * FROM health_profiles'),
    ('table traitements',     'SELECT * FROM health_profile_treatments'),
    ('table health_checkins', 'SELECT * FROM health_checkins'),
    ('table effets',          'SELECT * FROM checkin_side_effects')
) AS t (label, query) \g /dev/null

SELECT give_consent(pg_temp.uid(), 'Health data', 'v0.1') \g /dev/null
DO $$
DECLARE r RECORD;
BEGIN
    ASSERT NOT EXISTS (SELECT FROM get_health_profile(pg_temp.uid())), 'parcours vide';
    PERFORM save_health_profile(pg_temp.uid(), 'Breast', 'In active treatment', '1–2 yrs',
                                2024, 'Public hospital', true, '{Surgery,Chemotherapy,Surgery}');
    SELECT * INTO STRICT r FROM get_health_profile(pg_temp.uid());
    ASSERT r.diagnosis_year = 2024 AND r.health_consent_version = 'v0.1'
       AND r.treatment_types = '{Chemotherapy,Surgery}', 'parcours relu';
    -- Un nouvel enregistrement remplace tout, y compris les traitements.
    PERFORM save_health_profile(pg_temp.uid(), NULL, NULL, NULL, NULL, NULL, NULL, '{Radiotherapy}');
    SELECT * INTO STRICT r FROM get_health_profile(pg_temp.uid());
    ASSERT r.cancer_type IS NULL AND r.treatment_types = '{Radiotherapy}', 'remplacement';

    PERFORM add_checkin(pg_temp.uid(), CURRENT_DATE - 1, '{Pain,Fatigue}');
    PERFORM add_checkin(pg_temp.uid(), CURRENT_DATE, '{}');
    ASSERT (SELECT array_agg(cardinality(side_effects)) FROM get_checkins(pg_temp.uid()))
         = '{0,2}', 'bilans du plus récent au plus ancien';
    ASSERT export_my_data(pg_temp.uid()) #>> '{health,checkins,1,side_effects,0}' = 'Fatigue'
       AND export_my_data(pg_temp.uid()) #>> '{identity,phone_number}' = '+21600000001',
           'export avec accord santé';
END $$;

SELECT pg_temp.expect_error(label, '23514', query) FROM (VALUES
    ('année future',     $q$SELECT save_health_profile(pg_temp.uid(), NULL, NULL, NULL, extract(year FROM now())::INT + 1, NULL, NULL, NULL)$q$),
    ('année trop ancienne', $q$SELECT save_health_profile(pg_temp.uid(), NULL, NULL, NULL, 1949, NULL, NULL, NULL)$q$),
    ('effet inconnu',    $q$SELECT add_checkin(pg_temp.uid(), CURRENT_DATE, '{Inconnu}')$q$)
) AS t (label, query) \g /dev/null

-- Même si un droit direct était accordé par erreur, la RLS filtre les lignes.
RESET ROLE;
GRANT SELECT ON health_profiles, health_profile_treatments,
                health_checkins, checkin_side_effects TO chifaa_app;
SET LOCAL ROLE chifaa_app;
DO $$ BEGIN
    ASSERT (SELECT count(*) FROM health_profiles WHERE user_pid = pg_temp.uid()) = 1
       AND (SELECT count(*) FROM health_profile_treatments WHERE user_pid = pg_temp.uid()) = 1
       AND (SELECT count(*) FROM health_checkins WHERE user_pid = pg_temp.uid()) = 2
       AND (SELECT count(*) FROM checkin_side_effects e JOIN health_checkins c USING (checkin_id)
            WHERE c.user_pid = pg_temp.uid()) = 2, 'RLS avec accord';
END $$;
-- Sans jointure plus bas : la politique de chaque table est testée seule.
SELECT array_agg(checkin_id) AS checkins FROM get_checkins(pg_temp.uid()) \gset
SELECT withdraw_consent(pg_temp.uid(), 'Health data') \g /dev/null
SELECT pg_temp.expect_error('parcours après retrait', '42501',
    'SELECT * FROM get_health_profile(pg_temp.uid())') \g /dev/null
SELECT pg_temp.expect_error('bilans après retrait', '42501',
    'SELECT * FROM get_checkins(pg_temp.uid())') \g /dev/null
SELECT set_config('test.checkins', :'checkins', true) \g /dev/null
DO $$ BEGIN
    ASSERT NOT EXISTS (SELECT FROM health_profiles WHERE user_pid = pg_temp.uid()), 'RLS parcours';
    ASSERT NOT EXISTS (SELECT FROM health_profile_treatments WHERE user_pid = pg_temp.uid()), 'RLS traitements';
    ASSERT NOT EXISTS (SELECT FROM health_checkins WHERE user_pid = pg_temp.uid()), 'RLS bilans';
    ASSERT NOT EXISTS (SELECT FROM checkin_side_effects
                       WHERE checkin_id = ANY (current_setting('test.checkins')::UUID[])), 'RLS effets';
    ASSERT NOT export_my_data(pg_temp.uid()) ? 'health', 'export sans accord santé';
END $$;
RESET ROLE;
REVOKE SELECT ON health_profiles, health_profile_treatments,
                 health_checkins, checkin_side_effects FROM chifaa_app;
DO $$ BEGIN
    ASSERT EXISTS (SELECT FROM health_profiles WHERE user_pid = pg_temp.uid()), 'données conservées';
END $$;

-- ---------------------------------------------------------------------
-- 3. Journal d'accès en ajout seul
-- ---------------------------------------------------------------------
SET LOCAL ROLE chifaa_app;
SELECT log_access('ZZ-99', 'safety_events', 'test', 'Read', 'Audit') \g /dev/null
SELECT pg_temp.expect_error(label, '42501', query) FROM (VALUES
    ('journal : écriture directe', $q$INSERT INTO access_log (staff_id, table_name, record_ref, action, purpose)
                                      VALUES ('ZZ-99', 'x', 'x', 'Read', 'Audit')$q$),
    ('journal : UPDATE, appli',    $q$UPDATE access_log SET purpose = 'Other'$q$),
    ('journal : DELETE, appli',    'DELETE FROM access_log'),
    ('journal : TRUNCATE, appli',  'TRUNCATE access_log')
) AS t (label, query) \g /dev/null
RESET ROLE;
-- Même l'administrateur est arrêté, par les triggers.
SELECT pg_temp.expect_error(label, 'P0001', query) FROM (VALUES
    ('journal : UPDATE',   $q$UPDATE access_log SET purpose = 'Other'$q$),
    ('journal : DELETE',   'DELETE FROM access_log'),
    ('journal : TRUNCATE', 'TRUNCATE access_log'),
    -- 4. Comptes de l'équipe.
    ('supprimer un compte de l''équipe', $q$DELETE FROM staff WHERE staff_id = 'ZZ-99'$q$)
) AS t (label, query) \g /dev/null

-- ---------------------------------------------------------------------
-- 5. Événements de sécurité
-- ---------------------------------------------------------------------
INSERT INTO chat_sessions (session_id, user_pid, channel, started_at)
VALUES ('00000000-0000-4000-8000-000000000001', pg_temp.uid(), 'App', now());
INSERT INTO messages (message_id, session_id, sender_role, message_timestamp, message_text)
VALUES ('00000000-0000-4000-8000-000000000002', '00000000-0000-4000-8000-000000000001',
        'User', now(), 'Message fictif');
-- Alerte vieille de 3 heures : seul l'administrateur peut choisir cette date.
INSERT INTO safety_events (event_id, user_pid, session_id, trigger_type, severity, flagged_at)
VALUES ('00000000-0000-4000-8000-000000000003', pg_temp.uid(),
        '00000000-0000-4000-8000-000000000001', 'Keyword match', 'Low', now() - INTERVAL '3 hours'),
       ('00000000-0000-4000-8000-000000000004', pg_temp.uid(), NULL, 'Other', 'Critical', now());
SET LOCAL ROLE chifaa_app;
DO $$
DECLARE e CONSTANT UUID := '00000000-0000-4000-8000-000000000003';
BEGIN
    UPDATE safety_events SET event_status = 'In progress', reviewer_id = 'ZZ-99' WHERE event_id = e;
    ASSERT (SELECT resolved_at IS NULL AND resolution_delay IS NULL
            FROM safety_queue WHERE event_id = e), 'pas encore résolu';
    UPDATE safety_events SET event_status = 'Resolved' WHERE event_id = e;
    ASSERT (SELECT resolution_delay = INTERVAL '3 hours'
            FROM safety_queue WHERE event_id = e), 'délai calculé';
    ASSERT (SELECT array_agg(severity::TEXT) FROM (SELECT severity FROM safety_queue
            WHERE event_id::TEXT LIKE '00000000-0000-4000-8000-%') q)
         = '{Critical,Low}', 'tri par gravité';
END $$;
RESET ROLE;
SELECT pg_temp.expect_error('effacer la date de résolution', 'P0001',
    $q$UPDATE safety_events SET resolved_at = NULL
       WHERE event_id = '00000000-0000-4000-8000-000000000003'$q$) \g /dev/null

-- ---------------------------------------------------------------------
-- 6. Fiches : approbation, versions et visibilité
-- ---------------------------------------------------------------------
SET LOCAL ROLE chifaa_app;
DO $$
DECLARE v_old TEXT; v_new TEXT;
BEGIN
    INSERT INTO kb_items (title, topic, content_text, language, source_type,
                          source_reference, content_version)
    VALUES ('Fiche fictive', 'Test', 'Texte fictif', 'French', 'Institutional',
            'Source fictive', 'v1.9') RETURNING content_id INTO v_old;
    ASSERT NOT EXISTS (SELECT FROM visible_kb_items WHERE content_id = v_old), 'brouillon masqué';
    PERFORM pg_temp.expect_error('approuver sans relecteur', '23514', format(
        $q$UPDATE kb_items SET approval_status = 'Clinically approved', review_date = CURRENT_DATE
           WHERE content_id = %L$q$, v_old));
    UPDATE kb_items SET approval_status = 'Clinically approved', clinical_reviewer = 'ZZ-98',
                        review_date = CURRENT_DATE - 10, expiry_date = CURRENT_DATE
    WHERE content_id = v_old;
    ASSERT EXISTS (SELECT FROM visible_kb_items WHERE content_id = v_old), 'fiche visible';
    PERFORM pg_temp.expect_error('modifier une fiche approuvée', 'P0001', format(
        $q$UPDATE kb_items SET content_text = 'Autre' WHERE content_id = %L$q$, v_old));

    v_new := new_kb_version(v_old);
    ASSERT (SELECT superseded_by FROM kb_items WHERE content_id = v_old) = v_new, 'remplacement';
    ASSERT (SELECT approval_status = 'Draft' AND content_version = 'v1.10'
                   AND clinical_reviewer IS NULL AND review_date IS NULL
            FROM kb_items WHERE content_id = v_new), 'nouvelle version';
    PERFORM pg_temp.expect_error('deux versions suivantes', 'P0001',
        format('SELECT new_kb_version(%L)', v_old));

    UPDATE kb_items SET expiry_date = CURRENT_DATE - 1 WHERE content_id = v_old;
    ASSERT NOT EXISTS (SELECT FROM visible_kb_items WHERE content_id = v_old), 'fiche expirée';
    ASSERT (SELECT array_agg(org_id::TEXT) FROM stale_organisations
            WHERE org_id IN ('ORG-998', 'ORG-999')) = '{ORG-999}', 'service à revérifier';
END $$;

-- ---------------------------------------------------------------------
-- 7. Contraintes diverses
-- ---------------------------------------------------------------------
INSERT INTO organisation_languages VALUES ('ORG-998', 'French');
INSERT INTO game_attempts (attempt_id, user_pid, module_id, attempt_number, completion_status)
VALUES ('00000000-0000-4000-8000-000000000005', pg_temp.uid(), 'GM-99', 1, 'Started');
INSERT INTO survey_responses (response_id, user_pid, consent_id, survey_wave, survey_date)
SELECT '00000000-0000-4000-8000-000000000006', user_pid, consent_id, 'W1', CURRENT_DATE
FROM consents WHERE user_pid = pg_temp.uid() AND consent_purpose = 'Survey';
INSERT INTO survey_unmet_needs VALUES ('00000000-0000-4000-8000-000000000006', 'Legal');
SELECT pg_temp.expect_error(label, state, query) FROM (VALUES
    ('langue en double',       '23505', $q$INSERT INTO organisation_languages VALUES ('ORG-998', 'French')$q$),
    ('besoin en double',       '23505', $q$INSERT INTO survey_unmet_needs VALUES ('00000000-0000-4000-8000-000000000006', 'Legal')$q$),
    ('tentative en double',    '23505', $q$INSERT INTO game_attempts (attempt_id, user_pid, module_id, attempt_number, completion_status)
                                           VALUES (gen_random_uuid(), pg_temp.uid(), 'GM-99', 1, 'Started')$q$),
    ('terminée sans date',     '23514', $q$UPDATE game_attempts SET completion_status = 'Completed'
                                           WHERE attempt_id = '00000000-0000-4000-8000-000000000005'$q$),
    ('antidater une demande',  '42501', $q$INSERT INTO data_requests (user_pid, record_type, received_at)
                                           VALUES (pg_temp.uid(), 'Access request', '2020-01-01')$q$),
    ('créer un compte équipe', '42501', $q$INSERT INTO staff (staff_id, login, password_hash, role)
                                           VALUES ('ZZ-97', 'intrus', 'x', 'Admin')$q$),
    ('changer de rôle',        '42501', $q$UPDATE staff SET role = 'Admin'$q$)
) AS t (label, state, query) \g /dev/null
RESET ROLE;
SELECT pg_temp.expect_error('module utilisé', '23503',
    $q$DELETE FROM game_modules WHERE module_id = 'GM-99'$q$) \g /dev/null

-- Tableau de bord : 4 personnes masquées, 5 affichées. Plusieurs messages par
-- personne : c'est bien le nombre de personnes qui compte.
DO $$
DECLARE u UUID; s UUID;
BEGIN
    FOR i IN 1..5 LOOP
        u := register_user('+2160000001' || i, NULL, '40–49', 'TN-51', 'French',
                           true, true, false, false, 'v0.1');
        s := gen_random_uuid();
        INSERT INTO chat_sessions VALUES (s, u, 'App', now(), NULL);
        INSERT INTO messages (message_id, session_id, sender_role, message_timestamp,
                              message_text, topic_tag)
        SELECT gen_random_uuid(), s, 'User', now(), 'Message fictif', 'zz-test'
        FROM generate_series(1, 3);
        ASSERT (SELECT count(*) FROM dashboard_stats WHERE group_label = 'zz-test')
             = CASE WHEN i < 5 THEN 0 ELSE 1 END, 'seuil de 5 personnes';
    END LOOP;
END $$;

-- ---------------------------------------------------------------------
-- 8. Suppression de compte : données effacées, preuves conservées
-- ---------------------------------------------------------------------
SELECT pg_temp.uid() AS uid \gset
SELECT set_config('test.uid', :'uid', true) \g /dev/null
SET LOCAL ROLE chifaa_app;
DO $$
DECLARE
    u CONSTANT UUID := current_setting('test.uid')::UUID;
    v_consents TEXT[] := ARRAY(SELECT consent_id FROM consents WHERE user_pid = u);
    v_open TEXT; v_request TEXT;
BEGIN
    -- Demande faite depuis l'application, puis traitée par l'équipe.
    INSERT INTO data_requests (user_pid, record_type) VALUES (u, 'Deletion request')
    RETURNING request_id INTO v_open;
    v_request := delete_account(u);
    ASSERT v_request = v_open, 'demande ouverte réutilisée';
    ASSERT (SELECT user_pid IS NULL AND closed_at = CURRENT_DATE
            FROM data_requests WHERE request_id = v_request), 'demande conservée';
    ASSERT cardinality(v_consents) = 3
       AND (SELECT count(*) FROM consents
            WHERE consent_id = ANY (v_consents) AND user_pid IS NULL) = 3, 'consentements conservés';
    ASSERT (SELECT count(*) FROM safety_events
            WHERE event_id IN ('00000000-0000-4000-8000-000000000003',
                               '00000000-0000-4000-8000-000000000004')
              AND user_pid IS NULL AND session_id IS NULL) = 2, 'alertes conservées';
    ASSERT find_login('+21600000001') IS NULL, 'connexion impossible';

    -- Sans demande ouverte, la fonction en crée une.
    v_request := delete_account(find_login('+21600000011'));
    ASSERT (SELECT record_type FROM data_requests WHERE request_id = v_request)
         = 'Deletion request', 'demande créée';
    PERFORM pg_temp.expect_error('supprimer deux fois', 'P0001', format('SELECT delete_account(%L)', u));
END $$;
RESET ROLE;
DO $$
DECLARE u CONSTANT UUID := current_setting('test.uid')::UUID; t TEXT; n BIGINT;
BEGIN
    -- Toutes les tables qui portent user_pid, sans en oublier.
    FOR t IN SELECT c.table_name FROM information_schema.columns c
             JOIN information_schema.tables b USING (table_schema, table_name)
             WHERE c.table_schema = 'public' AND c.column_name = 'user_pid'
               AND b.table_type = 'BASE TABLE' LOOP
        EXECUTE format('SELECT count(*) FROM %I WHERE user_pid = $1', t) INTO n USING u;
        ASSERT n = 0, 'reste dans ' || t;
    END LOOP;
    ASSERT NOT EXISTS (SELECT FROM messages WHERE message_id = '00000000-0000-4000-8000-000000000002')
       AND NOT EXISTS (SELECT FROM survey_unmet_needs
                       WHERE response_id = '00000000-0000-4000-8000-000000000006'), 'cascade indirecte';
END $$;

ROLLBACK;
\echo TESTS OK
