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
-- Les numéros commencent par +2160 : ils ne sont attribués à personne.
CREATE FUNCTION pg_temp.reg(
    phone TEXT DEFAULT '+21600000001', nickname TEXT DEFAULT 'شفاء',
    age TEXT DEFAULT '40–49', gov TEXT DEFAULT 'TN-51', lang TEXT DEFAULT 'Darija',
    adult BOOLEAN DEFAULT true, service BOOLEAN DEFAULT true,
    health BOOLEAN DEFAULT false, survey BOOLEAN DEFAULT true,
    version TEXT DEFAULT 'v0.1') RETURNS UUID
LANGUAGE sql AS $$
    SELECT public.register_user(phone, nickname, age, gov, lang, adult,
                                service, health, survey, version);
$$;

-- Consentements actifs d'une personne, par ordre alphabétique.
CREATE FUNCTION pg_temp.given(p_user UUID) RETURNS TEXT
LANGUAGE sql AS $$
    SELECT string_agg(consent_purpose, ',' ORDER BY consent_purpose)
    FROM public.consents WHERE user_pid = p_user AND consent_status = 'Given';
$$;

-- Les fonctions de test sont interdites par défaut, comme toutes les autres.
GRANT EXECUTE ON FUNCTION
    pg_temp.expect_error(TEXT, TEXT, TEXT), pg_temp.given(UUID),
    pg_temp.reg(TEXT, TEXT, TEXT, TEXT, TEXT, BOOLEAN, BOOLEAN, BOOLEAN, BOOLEAN, TEXT)
TO chifaa_app;

-- Tout est exécuté avec les droits réels de l'application.
SET LOCAL ROLE chifaa_app;

-- 1. Inscription valide : profil, connexion et consentements indépendants.
DO $$
DECLARE v UUID := pg_temp.reg();
BEGIN
    ASSERT (SELECT (age_band, governorate, preferred_language, access_channel)::TEXT
            FROM users WHERE user_pid = v) = '(40–49,TN-51,Darija,App)', 'profil';
    ASSERT find_login('+21600000001') = v, 'connexion';
    ASSERT find_login('+21600000099') IS NULL, 'compte inconnu';
    ASSERT pg_temp.given(v) = 'Service use,Survey', 'consentements';
    ASSERT NOT has_consent(v, 'Health data'), 'santé jamais supposée';
    ASSERT (SELECT bool_and(consent_id ~ '^CS-[0-9]{5}$' AND capture_method = 'In-app')
            FROM consents WHERE user_pid = v), 'format du registre';

    -- Retirer un accord ne touche pas aux autres, et l'historique reste.
    PERFORM withdraw_consent(v, 'Survey');
    ASSERT pg_temp.given(v) = 'Service use', 'retrait indépendant';
    PERFORM give_consent(v, 'Survey', 'v0.1');
    ASSERT pg_temp.given(v) = 'Service use,Survey', 'nouvel accord';
    ASSERT (SELECT count(*) FROM consents WHERE user_pid = v) = 3, 'historique';

    -- Même version : rien à refaire. Nouvelle version : l'ancien accord expire.
    PERFORM give_consent(v, 'Service use', 'v0.1');
    ASSERT (SELECT count(*) FROM consents WHERE user_pid = v) = 3, 'doublon évité';
    PERFORM give_consent(v, 'Service use', 'v0.2');
    ASSERT (SELECT string_agg(consent_version || '=' || consent_status, ',' ORDER BY consent_id)
            FROM consents WHERE user_pid = v AND consent_purpose = 'Service use')
         = 'v0.1=Expired,v0.2=Given', 'nouvelle version';
END $$;

-- 2. Le surnom est facultatif ; une réponse absente vaut refus.
DO $$
DECLARE v UUID := pg_temp.reg('+21600000002', nickname => '  ', health => NULL, survey => NULL);
BEGIN
    ASSERT pg_temp.given(v) = 'Service use', 'réponse absente';
END $$;

-- 3. Refus attendus.
SELECT pg_temp.expect_error(label, state, query) FROM (VALUES
    ('mineure',                  'P0001', $q$SELECT pg_temp.reg('+21600000009', adult => false)$q$),
    ('âge sans réponse',         'P0001', $q$SELECT pg_temp.reg('+21600000009', adult => NULL)$q$),
    ('service refusé',           'P0001', $q$SELECT pg_temp.reg('+21600000009', service => false)$q$),
    ('service sans réponse',     'P0001', $q$SELECT pg_temp.reg('+21600000009', service => NULL)$q$),
    ('téléphone en double',      '23505', $q$SELECT pg_temp.reg()$q$),
    ('téléphone trop court',     'P0001', $q$SELECT pg_temp.reg('+123')$q$),
    ('téléphone sans indicatif', 'P0001', $q$SELECT pg_temp.reg('00000009')$q$),
    ('téléphone absent',         'P0001', $q$SELECT pg_temp.reg(NULL)$q$),
    ('tranche d''âge inconnue',  '23514', $q$SELECT pg_temp.reg('+21600000009', age => '12-17')$q$),
    ('gouvernorat inconnu',      '23514', $q$SELECT pg_temp.reg('+21600000009', gov => 'TN-99')$q$),
    ('langue absente',           '23502', $q$SELECT pg_temp.reg('+21600000009', lang => NULL)$q$),
    ('version mal formée',       '23514', $q$SELECT pg_temp.reg('+21600000009', version => '1')$q$),
    ('version absente',          '23502', $q$SELECT pg_temp.reg('+21600000009', version => NULL)$q$),
    ('finalité non proposée',    'P0001', $q$SELECT give_consent(gen_random_uuid(), 'Recording', 'v0.1')$q$),
    -- Droits de l'application.
    ('lire identities',          '42501', 'SELECT * FROM identities'),
    ('créer un profil seul',     '42501', $q$INSERT INTO users (age_band, governorate, preferred_language, age_confirmed_18plus)
                                             VALUES ('40–49', 'TN-51', 'MSA', true)$q$),
    ('supprimer un profil',      '42501', 'DELETE FROM users'),
    ('modifier un consentement', '42501', $q$UPDATE consents SET consent_status = 'Given'$q$),
    ('supprimer un consentement','42501', 'DELETE FROM consents'),
    ('ajouter un consentement',  '42501', $q$INSERT INTO consents (consent_purpose, consent_version, consent_status, capture_method)
                                             VALUES ('Survey', 'v0.1', 'Given', 'In-app')$q$),
    ('lire la clé',              '42501', 'SELECT session_key()'),
    ('chiffrer directement',     '42501', $q$SELECT encrypt_value('x')$q$),
    ('déchiffrer directement',   '42501', $q$SELECT decrypt_value('x')$q$),
    ('calculer une empreinte',   '42501', $q$SELECT hash_phone('x')$q$)
) AS t (label, state, query) \g /dev/null

-- 4. Une inscription refusée ne laisse aucune trace.
DO $$ BEGIN
    ASSERT find_login('+21600000009') IS NULL, 'compte partiel';
END $$;

-- 5. Côté administrateur : rien de lisible en base, historique protégé.
RESET ROLE;
SELECT pg_temp.expect_error('réécrire une version', 'P0001',
    $q$UPDATE consents SET consent_version = 'v9.9'$q$) \g /dev/null
SELECT pg_temp.expect_error('annuler un retrait', 'P0001',
    $q$UPDATE consents SET consent_status = 'Given', withdrawn_at = NULL
       WHERE consent_status = 'Withdrawn'$q$) \g /dev/null
DO $$
DECLARE r RECORD;
BEGIN
    ASSERT NOT EXISTS (SELECT FROM identities i
                       WHERE strpos(i::TEXT, encode('+21600000001', 'hex')) > 0
                          OR strpos(i::TEXT, encode(convert_to('شفاء', 'UTF8'), 'hex')) > 0
                          OR strpos(i::TEXT, '+21600000001') > 0), 'donnée en clair';
    SELECT * INTO STRICT r FROM identities WHERE user_pid = find_login('+21600000001');
    ASSERT decrypt_value(r.phone_number_enc) = '+21600000001'
       AND decrypt_value(r.display_name_enc) = 'شفاء', 'déchiffrement';
    ASSERT (SELECT display_name_enc IS NULL FROM identities
            WHERE user_pid = find_login('+21600000002')), 'surnom vide';
END $$;

-- 6. Sans clé ou avec une mauvaise clé : aucun accès.
SELECT set_config('app.encryption_key', '', true) \g /dev/null
SELECT pg_temp.expect_error('clé absente', 'P0001', $q$SELECT find_login('+21600000001')$q$) \g /dev/null
SELECT set_config('app.encryption_key', 'une-autre-cle-de-test-0123456789-xyz', true) \g /dev/null
SELECT pg_temp.expect_error('mauvaise clé', '39000',
    'SELECT decrypt_value(phone_number_enc) FROM identities') \g /dev/null
DO $$ BEGIN
    ASSERT find_login('+21600000001') IS NULL, 'connexion avec une mauvaise clé';
END $$;

ROLLBACK;
\echo TESTS OK
