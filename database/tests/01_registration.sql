-- =====================================================================
-- Tests de M1, avec des données fictives. Tout est annulé à la fin.
-- Le script s'arrête à la première erreur ; sinon il affiche « TESTS OK ».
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

-- Inscription de référence ; chaque test remplace un seul argument.
CREATE FUNCTION pg_temp.reg(
    email TEXT DEFAULT 'Test@Exemple.com', birth DATE DEFAULT '1985-05-15',
    personal BOOLEAN DEFAULT true, health BOOLEAN DEFAULT false, notif BOOLEAN DEFAULT true,
    pwd TEXT DEFAULT '$2b$12$hashfictifhashfictifhashfictif', phone TEXT DEFAULT '+21600000000',
    first TEXT DEFAULT 'شفاء', version TEXT DEFAULT 'v0-provisoire') RETURNS UUID
LANGUAGE sql AS $$
    SELECT public.register_user(first, 'Fictive', email, phone, birth, pwd,
                                personal, health, notif, version);
$$;

-- Les fonctions de test sont interdites par défaut, comme toutes les autres.
GRANT EXECUTE ON FUNCTION
    pg_temp.expect_error(TEXT, TEXT, TEXT),
    pg_temp.reg(TEXT, DATE, BOOLEAN, BOOLEAN, BOOLEAN, TEXT, TEXT, TEXT, TEXT)
TO chifaa_app;

-- Tout est exécuté avec les droits réels de l'application.
SET LOCAL ROLE chifaa_app;

-- 1. Inscription valide : identité relue, e-mail normalisé, consentements indépendants.
DO $$
DECLARE v UUID := pg_temp.reg(); r RECORD;
BEGIN
    SELECT * INTO STRICT r FROM get_identity(v);
    ASSERT r.first_name = 'شفاء' AND r.email = 'test@exemple.com'
       AND r.phone = '+21600000000' AND r.birth_date = '1985-05-15', 'identité';
    ASSERT (SELECT user_id FROM find_login(' TEST@exemple.com ')) = v, 'connexion';
    ASSERT NOT EXISTS (SELECT FROM find_login('autre@exemple.com')), 'compte inconnu';
    ASSERT (SELECT string_agg(consent_type || '=' || granted, ',' ORDER BY consent_type)
            FROM current_consents WHERE user_id = v)
         = 'PERSONAL_DATA=true,HEALTH_DATA=false,NOTIFICATIONS=true', 'consentements';

    -- Changer d'avis : la dernière réponse compte, l'historique reste.
    INSERT INTO consents (user_id, consent_type, granted, text_version)
    VALUES (v, 'NOTIFICATIONS', false, 'v0-provisoire');
    ASSERT NOT (SELECT granted FROM current_consents
                WHERE user_id = v AND consent_type = 'NOTIFICATIONS'), 'retrait';
    ASSERT (SELECT granted FROM current_consents
            WHERE user_id = v AND consent_type = 'PERSONAL_DATA'), 'indépendance';
    ASSERT (SELECT count(*) FROM consents WHERE user_id = v) = 4, 'historique';
END $$;

-- 2. Âge : 18 ans aujourd'hui est accepté, 18 ans demain est refusé.
SELECT pg_temp.reg('majeure@exemple.com', (current_date - INTERVAL '18 years')::DATE) \g /dev/null
SELECT pg_temp.expect_error('mineure', '23514',
    $q$SELECT pg_temp.reg('m@exemple.com', (current_date - INTERVAL '18 years')::DATE + 1)$q$) \g /dev/null

-- 3. Refus attendus.
SELECT pg_temp.expect_error(label, state, query) FROM (VALUES
    ('e-mail en double',         '23505', $q$SELECT pg_temp.reg('TEST@EXEMPLE.COM')$q$),
    ('e-mail invalide',          '23514', $q$SELECT pg_temp.reg('nom@exemple')$q$),
    ('e-mail absent',            '23514', $q$SELECT pg_temp.reg(NULL)$q$),
    ('date absente',             '23514', $q$SELECT pg_temp.reg('a@exemple.com', birth => NULL)$q$),
    ('date trop ancienne',       '23514', $q$SELECT pg_temp.reg('a@exemple.com', birth => '1800-01-01')$q$),
    ('téléphone invalide',       '23514', $q$SELECT pg_temp.reg('a@exemple.com', phone => '123')$q$),
    ('prénom vide',              '23514', $q$SELECT pg_temp.reg('a@exemple.com', first => '  ')$q$),
    ('mot de passe en clair',    '23514', $q$SELECT pg_temp.reg('a@exemple.com', pwd => 'Exemple-2026')$q$),
    ('données perso. refusées',  '23514', $q$SELECT pg_temp.reg('a@exemple.com', personal => false)$q$),
    ('santé sans réponse',       '23514', $q$SELECT pg_temp.reg('a@exemple.com', health => NULL)$q$),
    ('notif. sans réponse',      '23514', $q$SELECT pg_temp.reg('a@exemple.com', notif => NULL)$q$),
    ('version de texte absente', '23502', $q$SELECT pg_temp.reg('a@exemple.com', version => NULL)$q$),
    -- Droits de l'application.
    ('lire users',               '42501', 'SELECT * FROM users'),
    ('lire identities',          '42501', 'SELECT * FROM identities'),
    ('écrire users',             '42501', $q$INSERT INTO users (email_hash, password_hash) VALUES ('x', 'x')$q$),
    ('modifier un consentement', '42501', 'UPDATE consents SET granted = true'),
    ('supprimer un consentement','42501', 'DELETE FROM consents'),
    ('antidater un consentement','42501', $q$INSERT INTO consents (user_id, consent_type, granted, text_version, recorded_at)
                                             SELECT user_id, consent_type, true, 'x', '2000-01-01' FROM consents LIMIT 1$q$),
    ('lire la clé',              '42501', 'SELECT session_key()'),
    ('déchiffrer directement',   '42501', $q$SELECT decrypt_value('x')$q$)
) AS t (label, state, query) \g /dev/null

-- 4. Une inscription refusée ne laisse aucune trace.
DO $$ BEGIN
    ASSERT NOT EXISTS (SELECT FROM find_login('a@exemple.com')), 'compte partiel';
END $$;

-- 5. Côté administrateur : rien de lisible en base, historique protégé.
RESET ROLE;
SELECT pg_temp.expect_error('réécrire l''historique', 'P0001',
    'UPDATE consents SET granted = true') \g /dev/null
DO $$ BEGIN
    ASSERT NOT EXISTS (SELECT FROM identities i WHERE strpos(i::TEXT, encode('Fictive', 'hex')) > 0
                       OR strpos(i::TEXT, encode('test@exemple.com', 'hex')) > 0), 'donnée en clair';
END $$;

-- 6. Sans clé ou avec une mauvaise clé : aucun accès.
SELECT set_config('app.encryption_key', '', true) \g /dev/null
SELECT pg_temp.expect_error('clé absente', 'P0001', $q$SELECT * FROM find_login('test@exemple.com')$q$) \g /dev/null
SELECT set_config('app.encryption_key', 'une-autre-cle-de-test-0123456789-xyz', true) \g /dev/null
SELECT pg_temp.expect_error('mauvaise clé', '39000',
    'SELECT g.* FROM users u, get_identity(u.id) g') \g /dev/null

-- 7. Supprimer un compte efface aussi l'identité et les consentements.
DELETE FROM users;
DO $$ BEGIN
    ASSERT NOT EXISTS (SELECT FROM identities) AND NOT EXISTS (SELECT FROM consents), 'effacement';
END $$;

ROLLBACK;
\echo TESTS OK
