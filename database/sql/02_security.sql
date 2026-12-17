\set ON_ERROR_STOP on
BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;
ALTER DEFAULT PRIVILEGES REVOKE EXECUTE ON FUNCTIONS FROM PUBLIC;

-- Fonctions internes
CREATE FUNCTION session_key() RETURNS TEXT
LANGUAGE plpgsql STABLE SET search_path = public, pg_temp AS $$
DECLARE k TEXT := current_setting('app.encryption_key', true);
BEGIN
    IF k IS NULL OR length(k) < 32 THEN
        RAISE EXCEPTION 'Clé de chiffrement absente ou trop courte';
    END IF;
    RETURN k;
END $$;

CREATE FUNCTION encrypt_value(p TEXT) RETURNS BYTEA
LANGUAGE sql VOLATILE SET search_path = public, pg_temp AS $$
    SELECT pgp_sym_encrypt(p, session_key(), 'cipher-algo=aes256');
$$;

CREATE FUNCTION hash_phone(p TEXT) RETURNS CHAR(64)
LANGUAGE sql STABLE SET search_path = public, pg_temp AS $$
    SELECT encode(hmac(p, 'phone-index:' || session_key(), 'sha256'), 'hex');
$$;

-- Un seul accord actif par personne et par finalité
CREATE UNIQUE INDEX consents_one_active
    ON consents (user_pid, consent_purpose) WHERE consent_status = 'Given';

-- Seuls changements permis : retrait, expiration, détachement du compte
CREATE FUNCTION guard_consent_update() RETURNS TRIGGER
LANGUAGE plpgsql SET search_path = public, pg_temp AS $$
BEGIN
    IF ROW(NEW.consent_id, NEW.consent_purpose, NEW.consent_version,
           NEW.given_at, NEW.capture_method)
       IS DISTINCT FROM
       ROW(OLD.consent_id, OLD.consent_purpose, OLD.consent_version,
           OLD.given_at, OLD.capture_method)
       OR (NEW.user_pid IS NOT NULL AND NEW.user_pid IS DISTINCT FROM OLD.user_pid)
       OR (ROW(NEW.consent_status, NEW.withdrawn_at)
             IS DISTINCT FROM ROW(OLD.consent_status, OLD.withdrawn_at)
           AND NOT (OLD.consent_status = 'Given'
                    AND NEW.consent_status IN ('Withdrawn', 'Expired')))
    THEN
        RAISE EXCEPTION 'Modification de consentement interdite';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER consents_guard BEFORE UPDATE ON consents
FOR EACH ROW EXECUTE FUNCTION guard_consent_update();

-- Fonctions offertes au serveur
CREATE FUNCTION has_consent(p_user UUID, p_purpose TEXT) RETURNS BOOLEAN
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
    SELECT EXISTS (SELECT 1 FROM consents WHERE user_pid = p_user
        AND consent_purpose = p_purpose AND consent_status = 'Given');
$$;

CREATE FUNCTION give_consent(p_user UUID, p_purpose TEXT, p_version TEXT)
RETURNS VOID
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
BEGIN
    IF p_user IS NULL OR p_purpose IS NULL
       OR p_purpose NOT IN ('Service use', 'Health data', 'Survey') THEN
        RAISE EXCEPTION 'Demande de consentement invalide';
    END IF;
    -- Un nouveau texte remplace l'ancien accord
    UPDATE consents SET consent_status = 'Expired'
    WHERE user_pid = p_user AND consent_purpose = p_purpose
      AND consent_status = 'Given' AND consent_version <> p_version;

    INSERT INTO consents (user_pid, consent_purpose, consent_version,
                          consent_status, capture_method)
    VALUES (p_user, p_purpose, p_version, 'Given', 'In-app')
    ON CONFLICT (user_pid, consent_purpose) WHERE consent_status = 'Given'
    DO NOTHING;
END $$;

CREATE FUNCTION withdraw_consent(p_user UUID, p_purpose TEXT) RETURNS VOID
LANGUAGE sql SECURITY DEFINER SET search_path = public, pg_temp AS $$
    UPDATE consents SET consent_status = 'Withdrawn', withdrawn_at = now()
    WHERE user_pid = p_user AND consent_purpose = p_purpose
      AND consent_status = 'Given';
$$;

CREATE FUNCTION register_user(
    p_phone TEXT, p_display_name TEXT, p_age_band TEXT, p_governorate TEXT,
    p_language TEXT, p_is_adult BOOLEAN, p_consent_service BOOLEAN,
    p_consent_health BOOLEAN, p_consent_survey BOOLEAN, p_version TEXT
) RETURNS UUID
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE v_user UUID;
BEGIN
    IF p_is_adult IS NOT TRUE THEN
        RAISE EXCEPTION 'Inscription réservée aux 18 ans et plus';
    END IF;
    IF p_consent_service IS NOT TRUE THEN
        RAISE EXCEPTION 'Consentement au service obligatoire';
    END IF;
    IF p_phone IS NULL OR p_phone !~ '^\+[0-9]{8,15}$' THEN
        RAISE EXCEPTION 'Numéro invalide (format international attendu)';
    END IF;

    INSERT INTO users (age_band, governorate, preferred_language,
                       access_channel, age_confirmed_18plus)
    VALUES (p_age_band, p_governorate, p_language, 'App', TRUE)
    RETURNING user_pid INTO v_user;

    INSERT INTO identities (user_pid, phone_number_enc, phone_hash, display_name_enc)
    VALUES (v_user, encrypt_value(p_phone), hash_phone(p_phone),
            encrypt_value(nullif(btrim(p_display_name), '')));

    PERFORM give_consent(v_user, 'Service use', p_version);
    IF p_consent_health THEN
        PERFORM give_consent(v_user, 'Health data', p_version);
    END IF;
    IF p_consent_survey THEN
        PERFORM give_consent(v_user, 'Survey', p_version);
    END IF;
    RETURN v_user;
END $$;

CREATE FUNCTION find_login(p_phone TEXT) RETURNS UUID
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp AS $$
    SELECT user_pid FROM identities WHERE phone_hash = hash_phone(p_phone);
$$;

-- Droits du serveur
DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'chifaa_app') THEN
        CREATE ROLE chifaa_app NOLOGIN;
    END IF;
END $$;

REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO chifaa_app;
GRANT SELECT ON consents, users TO chifaa_app;
GRANT UPDATE (age_band, governorate, preferred_language, last_active_date)
    ON users TO chifaa_app;
GRANT EXECUTE ON FUNCTION
    has_consent(UUID, TEXT), give_consent(UUID, TEXT, TEXT),
    withdraw_consent(UUID, TEXT), find_login(TEXT),
    register_user(TEXT, TEXT, TEXT, TEXT, TEXT, BOOLEAN, BOOLEAN, BOOLEAN,
                  BOOLEAN, TEXT)
TO chifaa_app;

COMMIT;