-- =====================================================================
-- CHIFAA - 02_security.sql
-- Chiffrement, fonctions d'accès et droits.
--
-- Avant d'utiliser ces fonctions, le serveur fournit la clé à sa session :
--     SELECT set_config('app.encryption_key', $1, false);
-- La clé passe en paramètre ($1) pour ne pas apparaître dans les journaux.
-- =====================================================================
\set ON_ERROR_STOP on

BEGIN;

-- Par défaut, PostgreSQL laisse tout le monde exécuter une nouvelle fonction.
ALTER DEFAULT PRIVILEGES REVOKE EXECUTE ON FUNCTIONS FROM PUBLIC;

-- ---------------------------------------------------------------------
-- Fonctions internes (non accessibles à l'application)
-- ---------------------------------------------------------------------

-- Clé de la session. Échoue si elle manque, au lieu de mal chiffrer.
CREATE FUNCTION session_key() RETURNS TEXT
LANGUAGE plpgsql STABLE SET search_path = public, pg_temp AS $$
DECLARE
    k TEXT := current_setting('app.encryption_key', true);
BEGIN
    IF k IS NULL OR length(k) < 32 THEN
        RAISE EXCEPTION 'app.encryption_key absente ou trop courte (32 caractères minimum)';
    END IF;
    RETURN k;
END $$;

CREATE FUNCTION encrypt_value(p_value TEXT) RETURNS BYTEA
LANGUAGE sql VOLATILE SET search_path = public, pg_temp AS $$
    SELECT pgp_sym_encrypt(p_value, session_key(), 'cipher-algo=aes256');
$$;

CREATE FUNCTION decrypt_value(p_value BYTEA) RETURNS TEXT
LANGUAGE sql STABLE SET search_path = public, pg_temp AS $$
    SELECT pgp_sym_decrypt(p_value, session_key());
$$;

-- Empreinte avec clé (HMAC) : sans la clé, impossible de tester des adresses au hasard.
-- Le préfixe évite d'utiliser la même clé pour le chiffrement et pour l'empreinte.
CREATE FUNCTION hash_email(p_email TEXT) RETURNS BYTEA
LANGUAGE sql STABLE SET search_path = public, pg_temp AS $$
    SELECT hmac(lower(btrim(p_email)), 'email-index:' || session_key(), 'sha256');
$$;

-- L'historique des consentements ne se réécrit pas.
CREATE FUNCTION forbid_consent_update() RETURNS TRIGGER
LANGUAGE plpgsql SET search_path = public, pg_temp AS $$
BEGIN
    RAISE EXCEPTION 'Un consentement ne se modifie pas : ajouter une nouvelle réponse';
END $$;

CREATE TRIGGER consents_no_update
BEFORE UPDATE ON consents
FOR EACH ROW EXECUTE FUNCTION forbid_consent_update();

-- ---------------------------------------------------------------------
-- Fonctions offertes à l'application
-- SECURITY DEFINER : l'application passe par elles et ne peut pas
-- contourner les vérifications en écrivant directement dans les tables.
-- ---------------------------------------------------------------------

-- Crée le compte, l'identité et les trois consentements, ou rien du tout.
CREATE FUNCTION register_user(
    p_first_name            TEXT,
    p_last_name             TEXT,
    p_email                 TEXT,
    p_phone                 TEXT,
    p_birth_date            DATE,
    p_password_hash         TEXT,
    p_consent_personal      BOOLEAN,
    p_consent_health        BOOLEAN,
    p_consent_notifications BOOLEAN,
    p_text_version          TEXT
) RETURNS UUID
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_email   TEXT := lower(btrim(p_email));
    v_user_id UUID;
BEGIN
    IF p_consent_personal IS NULL OR p_consent_health IS NULL
       OR p_consent_notifications IS NULL THEN
        RAISE EXCEPTION 'Chaque consentement doit recevoir une réponse'
            USING ERRCODE = 'check_violation';
    END IF;
    -- Même règle que l'application : pas de compte sans cet accord.
    IF NOT p_consent_personal THEN
        RAISE EXCEPTION 'Compte impossible sans accord pour les données personnelles'
            USING ERRCODE = 'check_violation';
    END IF;

    -- Ces contrôles sont faits ici car les colonnes sont chiffrées : un CHECK
    -- sur la table ne verrait que des octets. Les messages ne citent pas les valeurs.
    IF coalesce(btrim(p_first_name), '') = '' OR coalesce(btrim(p_last_name), '') = '' THEN
        RAISE EXCEPTION 'Nom et prénom obligatoires' USING ERRCODE = 'check_violation';
    END IF;
    IF v_email IS NULL OR length(v_email) > 254 OR v_email !~ '^[^@\s]+@[^@\s]+\.[^@\s]+$' THEN
        RAISE EXCEPTION 'Adresse e-mail invalide' USING ERRCODE = 'check_violation';
    END IF;
    IF p_phone IS NULL OR p_phone !~ '^\+?[0-9]{8,15}$' THEN
        RAISE EXCEPTION 'Numéro de téléphone invalide' USING ERRCODE = 'check_violation';
    END IF;
    -- Déjà contrôlé par la table, mais PostgreSQL recopierait alors la ligne refusée
    -- dans ses journaux, donc un éventuel mot de passe en clair.
    IF p_password_hash IS NULL OR p_password_hash !~ '^\$(2[aby]|argon2id)\$.{20,}$' THEN
        RAISE EXCEPTION 'Le mot de passe doit être haché par le serveur'
            USING ERRCODE = 'check_violation';
    END IF;
    IF p_birth_date IS NULL OR p_birth_date <= current_date - INTERVAL '121 years' THEN
        RAISE EXCEPTION 'Date de naissance invalide' USING ERRCODE = 'check_violation';
    END IF;
    IF p_birth_date > current_date - INTERVAL '18 years' THEN
        RAISE EXCEPTION 'Inscription réservée aux personnes de 18 ans et plus'
            USING ERRCODE = 'check_violation';
    END IF;

    INSERT INTO users (email_hash, password_hash)
    VALUES (hash_email(v_email), p_password_hash)
    RETURNING id INTO v_user_id;

    INSERT INTO identities (user_id, first_name_enc, last_name_enc, email_enc, phone_enc,
                            birth_date_enc)
    VALUES (v_user_id,
            encrypt_value(btrim(p_first_name)),
            encrypt_value(btrim(p_last_name)),
            encrypt_value(v_email),
            encrypt_value(p_phone),
            encrypt_value(to_char(p_birth_date, 'YYYY-MM-DD')));

    INSERT INTO consents (user_id, consent_type, granted, text_version)
    VALUES (v_user_id, 'PERSONAL_DATA', p_consent_personal,      p_text_version),
           (v_user_id, 'HEALTH_DATA',   p_consent_health,        p_text_version),
           (v_user_id, 'NOTIFICATIONS', p_consent_notifications, p_text_version);

    RETURN v_user_id;
END $$;

-- Retrouve un compte pour la connexion. Le serveur compare ensuite le mot de passe.
CREATE FUNCTION find_login(p_email TEXT)
RETURNS TABLE (user_id UUID, password_hash TEXT)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
    SELECT u.id, u.password_hash FROM users u WHERE u.email_hash = hash_email(p_email);
$$;

-- Identité déchiffrée d'UNE personne. Aucune fonction ne renvoie la liste complète.
CREATE FUNCTION get_identity(p_user_id UUID)
RETURNS TABLE (first_name TEXT, last_name TEXT, email TEXT, phone TEXT, birth_date DATE)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
    SELECT decrypt_value(i.first_name_enc),
           decrypt_value(i.last_name_enc),
           decrypt_value(i.email_enc),
           decrypt_value(i.phone_enc),
           decrypt_value(i.birth_date_enc)::DATE
    FROM identities i
    WHERE i.user_id = p_user_id;
$$;

-- ---------------------------------------------------------------------
-- Rôle de l'application : le strict nécessaire.
-- Sans mot de passe ici : le compte de connexion du serveur sera créé
-- plus tard, hors du dépôt, puis rattaché à ce rôle.
-- ---------------------------------------------------------------------
CREATE ROLE chifaa_app NOLOGIN;

REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO chifaa_app;

-- Aucun accès direct à users ni à identities. Consentements : lire et ajouter.
GRANT SELECT ON consents, current_consents TO chifaa_app;
GRANT INSERT (user_id, consent_type, granted, text_version) ON consents TO chifaa_app;

GRANT EXECUTE ON FUNCTION
    register_user(TEXT, TEXT, TEXT, TEXT, DATE, TEXT, BOOLEAN, BOOLEAN, BOOLEAN, TEXT),
    find_login(TEXT),
    get_identity(UUID)
TO chifaa_app;

COMMIT;
