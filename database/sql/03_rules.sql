-- =====================================================================
-- CHIFAA - 03_rules.sql
-- Règles métier : triggers, vues, fonctions et droits des 18 tables
-- ajoutées après l'inscription. S'exécute après 02_security.sql.
-- =====================================================================
\set ON_ERROR_STOP on
BEGIN;

-- ---------------------------------------------------------------------
-- 1. access_log en ajout seul
-- Un administrateur PostgreSQL peut toujours désactiver un trigger : le
-- serveur ne doit donc jamais se connecter avec un compte administrateur.
-- ---------------------------------------------------------------------
CREATE FUNCTION forbid_access_log_change() RETURNS TRIGGER
LANGUAGE plpgsql SET search_path = public, pg_temp AS $$
BEGIN
    RAISE EXCEPTION 'Le journal d''accès est en ajout seul (% interdit)', TG_OP;
END $$;

CREATE TRIGGER access_log_no_change BEFORE UPDATE OR DELETE ON access_log
FOR EACH ROW EXECUTE FUNCTION forbid_access_log_change();

CREATE TRIGGER access_log_no_truncate BEFORE TRUNCATE ON access_log
FOR EACH STATEMENT EXECUTE FUNCTION forbid_access_log_change();

REVOKE UPDATE, DELETE, TRUNCATE ON access_log FROM PUBLIC, chifaa_app;

-- La date n'est pas un paramètre : une entrée ne peut pas être antidatée.
CREATE FUNCTION log_access(
    p_staff_id TEXT, p_table_name TEXT, p_record_ref TEXT, p_action TEXT, p_purpose TEXT
) RETURNS UUID
LANGUAGE sql SECURITY DEFINER SET search_path = public, pg_temp AS $$
    INSERT INTO access_log (staff_id, table_name, record_ref, action, purpose)
    VALUES (p_staff_id, p_table_name, p_record_ref, p_action, p_purpose)
    RETURNING log_id;
$$;

-- ---------------------------------------------------------------------
-- 2. Données de santé : aucune lecture sans consentement « Health data »
--
-- Deux protections :
--   a. chifaa_app n'a aucun droit direct sur ces 4 tables et passe par les
--      fonctions ci-dessous, qui vérifient le consentement ;
--   b. la Row Level Security filtre les lignes si un droit direct était
--      accordé par erreur plus tard. Elle ne s'applique ni au propriétaire
--      des tables ni à un administrateur.
--
-- Retrait du consentement santé : les données ne sont plus lisibles ni
-- modifiables, mais elles sont CONSERVÉES. Un retrait par erreur ne détruit
-- donc rien, et un nouvel accord les rend de nouveau lisibles. L'effacement
-- s'obtient par une demande de suppression (data_requests, delete_account).
-- Pour choisir l'effacement immédiat, il faudrait supprimer les lignes de
-- health_profiles et health_checkins dans withdraw_consent().
-- ---------------------------------------------------------------------
CREATE FUNCTION check_diagnosis_year() RETURNS TRIGGER
LANGUAGE plpgsql SET search_path = public, pg_temp AS $$
BEGIN
    IF NEW.diagnosis_year > extract(year FROM now()) THEN
        RAISE EXCEPTION 'L''année du diagnostic est dans le futur'
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER health_profiles_year
BEFORE INSERT OR UPDATE OF diagnosis_year ON health_profiles
FOR EACH ROW EXECUTE FUNCTION check_diagnosis_year();

REVOKE ALL ON health_profiles, health_profile_treatments,
              health_checkins, checkin_side_effects FROM PUBLIC, chifaa_app;

ALTER TABLE health_profiles           ENABLE ROW LEVEL SECURITY;
ALTER TABLE health_profile_treatments ENABLE ROW LEVEL SECURITY;
ALTER TABLE health_checkins           ENABLE ROW LEVEL SECURITY;
ALTER TABLE checkin_side_effects      ENABLE ROW LEVEL SECURITY;

CREATE POLICY health_consent ON health_profiles
    USING (has_consent(user_pid, 'Health data'));
CREATE POLICY health_consent ON health_checkins
    USING (has_consent(user_pid, 'Health data'));
CREATE POLICY health_consent ON health_profile_treatments
    USING (EXISTS (SELECT 1 FROM health_profiles p
                   WHERE p.user_pid = health_profile_treatments.user_pid
                     AND has_consent(p.user_pid, 'Health data')));
CREATE POLICY health_consent ON checkin_side_effects
    USING (EXISTS (SELECT 1 FROM health_checkins c
                   WHERE c.checkin_id = checkin_side_effects.checkin_id
                     AND has_consent(c.user_pid, 'Health data')));

-- Fonction interne : arrête tout si l'accord manque.
CREATE FUNCTION require_health_consent(p_user UUID) RETURNS VOID
LANGUAGE plpgsql STABLE SET search_path = public, pg_temp AS $$
BEGIN
    IF NOT has_consent(p_user, 'Health data') THEN
        RAISE EXCEPTION 'Consentement santé absent ou retiré'
            USING ERRCODE = 'insufficient_privilege';
    END IF;
END $$;

-- Aucune ligne si l'accord est donné mais le parcours pas encore rempli.
CREATE FUNCTION get_health_profile(p_user UUID)
RETURNS TABLE (
    cancer_type TEXT, care_phase TEXT, diagnosis_period_band TEXT,
    diagnosis_year SMALLINT, facility_type TEXT, fertility_info_interest BOOLEAN,
    treatment_types TEXT[], health_consent_version TEXT, updated_at TIMESTAMPTZ
)
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
BEGIN
    PERFORM require_health_consent(p_user);
    RETURN QUERY
    SELECT p.cancer_type::TEXT, p.care_phase::TEXT, p.diagnosis_period_band::TEXT,
           p.diagnosis_year, p.facility_type::TEXT, p.fertility_info_interest,
           ARRAY(SELECT t.treatment_type::TEXT FROM health_profile_treatments t
                 WHERE t.user_pid = p.user_pid ORDER BY 1),
           p.health_consent_version::TEXT, p.updated_at
    FROM health_profiles p WHERE p.user_pid = p_user;
END $$;

-- Du bilan le plus récent au plus ancien.
CREATE FUNCTION get_checkins(p_user UUID)
RETURNS TABLE (checkin_id UUID, checkin_date DATE, side_effects TEXT[])
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
BEGIN
    PERFORM require_health_consent(p_user);
    RETURN QUERY
    SELECT c.checkin_id, c.checkin_date,
           ARRAY(SELECT e.side_effect::TEXT FROM checkin_side_effects e
                 WHERE e.checkin_id = c.checkin_id ORDER BY 1)
    FROM health_checkins c WHERE c.user_pid = p_user
    ORDER BY c.checkin_date DESC, c.checkin_id;
END $$;

-- Crée ou remplace le parcours complet. NULL = sans réponse.
CREATE FUNCTION save_health_profile(
    p_user UUID, p_cancer_type TEXT, p_care_phase TEXT, p_diagnosis_period_band TEXT,
    p_diagnosis_year INTEGER, p_facility_type TEXT, p_fertility_info_interest BOOLEAN,
    p_treatment_types TEXT[]
) RETURNS VOID
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE v_version TEXT;
BEGIN
    PERFORM require_health_consent(p_user);
    -- Version du texte réellement accepté, lue dans le registre
    SELECT consent_version INTO STRICT v_version FROM consents
    WHERE user_pid = p_user AND consent_purpose = 'Health data'
      AND consent_status = 'Given';

    INSERT INTO health_profiles AS p (
        user_pid, cancer_type, care_phase, diagnosis_period_band, diagnosis_year,
        facility_type, fertility_info_interest, health_consent_version)
    VALUES (p_user, p_cancer_type, p_care_phase, p_diagnosis_period_band,
            p_diagnosis_year, p_facility_type, p_fertility_info_interest, v_version)
    ON CONFLICT (user_pid) DO UPDATE SET
        cancer_type = EXCLUDED.cancer_type,
        care_phase = EXCLUDED.care_phase,
        diagnosis_period_band = EXCLUDED.diagnosis_period_band,
        diagnosis_year = EXCLUDED.diagnosis_year,
        facility_type = EXCLUDED.facility_type,
        fertility_info_interest = EXCLUDED.fertility_info_interest,
        health_consent_version = EXCLUDED.health_consent_version,
        updated_at = now();

    DELETE FROM health_profile_treatments WHERE user_pid = p_user;
    INSERT INTO health_profile_treatments (user_pid, treatment_type)
    SELECT DISTINCT p_user, t FROM unnest(p_treatment_types) AS t;
END $$;

-- Un tableau vide signifie qu'aucun effet n'a été ressenti.
CREATE FUNCTION add_checkin(p_user UUID, p_date DATE, p_side_effects TEXT[]) RETURNS UUID
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE v_checkin UUID;
BEGIN
    PERFORM require_health_consent(p_user);
    INSERT INTO health_checkins (user_pid, checkin_date) VALUES (p_user, p_date)
    RETURNING checkin_id INTO v_checkin;

    INSERT INTO checkin_side_effects (checkin_id, side_effect)
    SELECT DISTINCT v_checkin, e FROM unnest(p_side_effects) AS e;
    RETURN v_checkin;
END $$;

-- ---------------------------------------------------------------------
-- 3. Événements de sécurité : date et délai de résolution
-- ---------------------------------------------------------------------
CREATE FUNCTION set_resolved_at() RETURNS TRIGGER
LANGUAGE plpgsql SET search_path = public, pg_temp AS $$
BEGIN
    IF TG_OP = 'UPDATE' AND OLD.resolved_at IS NOT NULL AND NEW.resolved_at IS NULL THEN
        RAISE EXCEPTION 'La date de résolution ne peut pas être effacée';
    END IF;
    IF NEW.event_status IN ('Resolved', 'Closed') AND NEW.resolved_at IS NULL THEN
        NEW.resolved_at := now();
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER safety_events_resolved BEFORE INSERT OR UPDATE ON safety_events
FOR EACH ROW EXECUTE FUNCTION set_resolved_at();

CREATE VIEW safety_queue AS
SELECT e.*, e.resolved_at - e.flagged_at AS resolution_delay
FROM safety_events e
ORDER BY CASE e.severity WHEN 'Critical' THEN 1 WHEN 'High' THEN 2
                         WHEN 'Medium' THEN 3 ELSE 4 END,
         e.flagged_at;

-- ---------------------------------------------------------------------
-- 4. Un compte de l'équipe se désactive, il ne se supprime pas
-- ---------------------------------------------------------------------
CREATE FUNCTION forbid_staff_delete() RETURNS TRIGGER
LANGUAGE plpgsql SET search_path = public, pg_temp AS $$
BEGIN
    RAISE EXCEPTION 'Un compte de l''équipe ne se supprime pas : utiliser active = FALSE';
END $$;

CREATE TRIGGER staff_no_delete BEFORE DELETE ON staff
FOR EACH ROW EXECUTE FUNCTION forbid_staff_delete();

-- ---------------------------------------------------------------------
-- 5. Versions des fiches
-- ---------------------------------------------------------------------

-- Le texte relu par un clinicien ne change plus : seul un brouillon se modifie.
CREATE FUNCTION guard_kb_content() RETURNS TRIGGER
LANGUAGE plpgsql SET search_path = public, pg_temp AS $$
BEGIN
    IF OLD.approval_status <> 'Draft'
       AND ROW(NEW.title, NEW.topic, NEW.content_text, NEW.language, NEW.source_type,
               NEW.source_reference, NEW.evidence_level, NEW.local_applicability,
               NEW.content_version)
           IS DISTINCT FROM
           ROW(OLD.title, OLD.topic, OLD.content_text, OLD.language, OLD.source_type,
               OLD.source_reference, OLD.evidence_level, OLD.local_applicability,
               OLD.content_version)
    THEN
        RAISE EXCEPTION 'Cette fiche n''est plus un brouillon : utiliser new_kb_version()';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER kb_items_guard BEFORE UPDATE ON kb_items
FOR EACH ROW EXECUTE FUNCTION guard_kb_content();

-- Copie la fiche en brouillon (v1.0 devient v1.1) et renvoie son identifiant.
-- La revue est à refaire : relecteur et dates ne sont pas copiés. L'ancienne
-- fiche garde son statut, à passer en « Retired » quand la nouvelle est approuvée.
CREATE FUNCTION new_kb_version(p_content_id TEXT) RETURNS TEXT
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_old   kb_items%ROWTYPE;
    v_parts TEXT[];
    v_new   TEXT;
BEGIN
    -- FOR UPDATE : deux demandes simultanées ne créent pas deux versions
    SELECT * INTO v_old FROM kb_items WHERE content_id = p_content_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Fiche inconnue : %', p_content_id;
    END IF;
    IF v_old.superseded_by IS NOT NULL THEN
        RAISE EXCEPTION 'La fiche % est déjà remplacée par %',
            p_content_id, v_old.superseded_by;
    END IF;

    v_parts := regexp_match(v_old.content_version, '^v([0-9]+)\.([0-9]+)$');
    INSERT INTO kb_items (title, topic, content_text, language, source_type,
                          source_reference, evidence_level, local_applicability,
                          content_version, is_fictional)
    VALUES (v_old.title, v_old.topic, v_old.content_text, v_old.language,
            v_old.source_type, v_old.source_reference, v_old.evidence_level,
            v_old.local_applicability,
            'v' || v_parts[1] || '.' || (v_parts[2]::INTEGER + 1), v_old.is_fictional)
    RETURNING content_id INTO v_new;

    UPDATE kb_items SET superseded_by = v_new WHERE content_id = p_content_id;
    RETURN v_new;
END $$;

-- ---------------------------------------------------------------------
-- 6. Vues
-- ---------------------------------------------------------------------

-- Seules fiches que l'application mobile peut montrer.
CREATE VIEW visible_kb_items AS
SELECT * FROM kb_items
WHERE approval_status = 'Clinically approved'
  AND (expiry_date IS NULL OR expiry_date >= CURRENT_DATE);

-- Services non vérifiés depuis plus de 12 mois.
CREATE VIEW stale_organisations AS
SELECT * FROM organisations
WHERE verified_date < CURRENT_DATE - INTERVAL '12 months';

-- Tableau de bord B7 : aucun chiffre pour un groupe de moins de 5 personnes.
-- count(DISTINCT user_pid) et non count(*) : 5 messages d'une seule personne
-- ne forment pas un groupe. Un compte supprimé (NULL) n'est pas compté.
CREATE VIEW dashboard_stats AS
SELECT 'active_users_30d' AS indicator, 'all' AS group_label,
       count(*)::NUMERIC AS value
FROM users WHERE last_active_date >= CURRENT_DATE - 30
HAVING count(*) >= 5
UNION ALL
SELECT 'messages_by_topic', m.topic_tag, count(*)
FROM messages m JOIN chat_sessions s USING (session_id)
WHERE m.sender_role = 'User' AND m.topic_tag IS NOT NULL
GROUP BY m.topic_tag HAVING count(DISTINCT s.user_pid) >= 5
UNION ALL
SELECT 'average_feedback', 'all', round(avg(m.user_feedback), 2)
FROM messages m JOIN chat_sessions s USING (session_id)
WHERE m.user_feedback IS NOT NULL
HAVING count(DISTINCT s.user_pid) >= 5
UNION ALL
SELECT 'safety_events_by_status', event_status, count(*)
FROM safety_events
GROUP BY event_status HAVING count(DISTINCT user_pid) >= 5;

-- ---------------------------------------------------------------------
-- 7. Suppression de compte
-- Les données personnelles partent en cascade ; consents, safety_events et
-- data_requests restent comme preuves, avec user_pid à NULL.
-- ---------------------------------------------------------------------
CREATE FUNCTION delete_account(p_user UUID) RETURNS TEXT
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE v_request TEXT;
BEGIN
    PERFORM 1 FROM users WHERE user_pid = p_user FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Compte inconnu';
    END IF;

    -- Termine la demande déjà ouverte depuis l'application, ou en crée une.
    UPDATE data_requests SET closed_at = CURRENT_DATE, outcome = 'Compte supprimé'
    WHERE request_id = (SELECT min(request_id) FROM data_requests
                        WHERE user_pid = p_user AND record_type = 'Deletion request'
                          AND closed_at IS NULL)
    RETURNING request_id INTO v_request;
    IF v_request IS NULL THEN
        INSERT INTO data_requests (user_pid, record_type, closed_at, outcome)
        VALUES (p_user, 'Deletion request', CURRENT_DATE, 'Compte supprimé')
        RETURNING request_id INTO v_request;
    END IF;

    DELETE FROM users WHERE user_pid = p_user;
    RETURN v_request;
END $$;

-- ---------------------------------------------------------------------
-- 8. Export des données (M7)
-- ---------------------------------------------------------------------

-- Fonction interne : sert uniquement à rendre ses données à la personne.
CREATE FUNCTION decrypt_value(p BYTEA) RETURNS TEXT
LANGUAGE sql STABLE SET search_path = public, pg_temp AS $$
    SELECT pgp_sym_decrypt(p, session_key());
$$;

-- La clé « health » n'existe que si le consentement santé est donné. Les
-- événements de sécurité, internes à l'équipe, ne sont pas inclus.
CREATE FUNCTION export_my_data(p_user UUID) RETURNS JSONB
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE v JSONB;
BEGIN
    SELECT jsonb_build_object(
        'exported_at', now(),
        'profile', to_jsonb(u),
        'identity', (
            SELECT jsonb_build_object('phone_number', decrypt_value(i.phone_number_enc),
                                      'display_name', decrypt_value(i.display_name_enc),
                                      'created_at', i.created_at)
            FROM identities i WHERE i.user_pid = p_user),
        'consents', (
            SELECT coalesce(jsonb_agg(to_jsonb(c) - 'user_pid' ORDER BY c.consent_id), '[]')
            FROM consents c WHERE c.user_pid = p_user),
        'chat_sessions', (
            SELECT coalesce(jsonb_agg(to_jsonb(s) - 'user_pid' || jsonb_build_object(
                'messages', (
                    SELECT coalesce(jsonb_agg(to_jsonb(m) - 'session_id'
                                              ORDER BY m.message_timestamp), '[]')
                    FROM messages m WHERE m.session_id = s.session_id))
                ORDER BY s.started_at), '[]')
            FROM chat_sessions s WHERE s.user_pid = p_user),
        'game_attempts', (
            SELECT coalesce(jsonb_agg(to_jsonb(g) - 'user_pid'
                                      ORDER BY g.module_id, g.attempt_number), '[]')
            FROM game_attempts g WHERE g.user_pid = p_user),
        'survey_responses', (
            SELECT coalesce(jsonb_agg(to_jsonb(r) - 'user_pid' || jsonb_build_object(
                'unmet_needs', ARRAY(SELECT n.need FROM survey_unmet_needs n
                                     WHERE n.response_id = r.response_id ORDER BY 1),
                'support_sources', ARRAY(SELECT x.source FROM survey_support_sources x
                                         WHERE x.response_id = r.response_id ORDER BY 1))
                ORDER BY r.survey_date), '[]')
            FROM survey_responses r WHERE r.user_pid = p_user),
        'data_requests', (
            SELECT coalesce(jsonb_agg(to_jsonb(d) - 'user_pid' - 'handled_by'
                                      ORDER BY d.request_id), '[]')
            FROM data_requests d WHERE d.user_pid = p_user))
    INTO v FROM users u WHERE u.user_pid = p_user;

    IF v IS NULL THEN
        RAISE EXCEPTION 'Compte inconnu';
    END IF;

    IF has_consent(p_user, 'Health data') THEN
        v := v || jsonb_build_object('health', jsonb_build_object(
            'profile', (SELECT to_jsonb(p) FROM get_health_profile(p_user) p),
            'checkins', (SELECT coalesce(jsonb_agg(to_jsonb(c)), '[]')
                         FROM get_checkins(p_user) c)));
    END IF;
    RETURN v;
END $$;

-- ---------------------------------------------------------------------
-- 9. Droits du serveur : le strict nécessaire
-- Le serveur vérifie en plus le rôle de la personne (section 2 du cahier des
-- charges) avant chaque requête : PostgreSQL ne connaît que chifaa_app.
-- Aucun DELETE, sauf sur les langues d'un service. Les comptes de l'équipe
-- sont créés par l'administratrice de la base.
-- ---------------------------------------------------------------------
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC;

GRANT SELECT ON staff, kb_items, organisations, organisation_languages,
    chat_sessions, messages, safety_events, game_modules, game_attempts,
    survey_responses, survey_unmet_needs, survey_support_sources,
    data_requests, access_log,
    visible_kb_items, stale_organisations, safety_queue, dashboard_stats
TO chifaa_app;

GRANT UPDATE (active) ON staff TO chifaa_app;

-- Fiches : toujours créées en brouillon, approuvées ensuite
GRANT INSERT (title, topic, content_text, language, source_type, source_reference,
              evidence_level, local_applicability, content_version, is_fictional),
      UPDATE (title, topic, content_text, language, source_type, source_reference,
              evidence_level, local_applicability, clinical_reviewer,
              approval_status, review_date, expiry_date)
    ON kb_items TO chifaa_app;
GRANT USAGE ON SEQUENCE kb_seq, request_seq TO chifaa_app;

GRANT INSERT ON organisations TO chifaa_app;
GRANT UPDATE (org_name, service_type, governorate, contact_phone, address, cost,
              verified_date, verification_method) ON organisations TO chifaa_app;
GRANT INSERT, DELETE ON organisation_languages TO chifaa_app;

GRANT INSERT ON chat_sessions, messages TO chifaa_app;
GRANT UPDATE (ended_at) ON chat_sessions TO chifaa_app;
GRANT UPDATE (user_feedback) ON messages TO chifaa_app;

GRANT INSERT (event_id, user_pid, session_id, org_id, trigger_type, severity),
      UPDATE (reviewer_id, org_id, severity, action_taken, event_status, referral_outcome)
    ON safety_events TO chifaa_app;

GRANT INSERT ON game_modules, game_attempts TO chifaa_app;
GRANT UPDATE (title, topic, active) ON game_modules TO chifaa_app;
GRANT UPDATE (pre_score, quiz_score, completion_status, completed_at)
    ON game_attempts TO chifaa_app;

GRANT INSERT ON survey_responses, survey_unmet_needs, survey_support_sources
    TO chifaa_app;

GRANT INSERT (user_pid, record_type),
      UPDATE (handled_by, closed_at, outcome, inpdp_notified)
    ON data_requests TO chifaa_app;

GRANT EXECUTE ON FUNCTION
    log_access(TEXT, TEXT, TEXT, TEXT, TEXT),
    get_health_profile(UUID), get_checkins(UUID),
    save_health_profile(UUID, TEXT, TEXT, TEXT, INTEGER, TEXT, BOOLEAN, TEXT[]),
    add_checkin(UUID, DATE, TEXT[]),
    new_kb_version(TEXT), delete_account(UUID), export_my_data(UUID)
TO chifaa_app;

COMMIT;
