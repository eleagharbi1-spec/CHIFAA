-- =====================================================================
-- CHIFAA - 01_schema.sql
-- Tables nécessaires à M1 (Inscription). Aucune donnée médicale ici.
--
-- ATTENTION : noms de tables et de colonnes PROVISOIRES, à comparer au
-- catalogue v0.5.
-- =====================================================================
\set ON_ERROR_STOP on

BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ---------------------------------------------------------------------
-- users : le compte technique, sans donnée lisible sur la personne.
-- Les futures tables (santé, suivi...) pointeront vers users, et jamais
-- vers identities : on ne peut donc pas les relier à un nom sans la clé.
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Empreinte de l'e-mail : permet la connexion et l'unicité sans le stocker en clair.
    email_hash    BYTEA       NOT NULL UNIQUE,
    -- Haché par le serveur (bcrypt ou argon2). Un mot de passe en clair est refusé.
    password_hash TEXT        NOT NULL
                  CHECK (password_hash ~ '^\$(2[aby]|argon2id)\$.{20,}$'),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- identities : données personnelles, toutes chiffrées (pgcrypto, AES-256).
-- ---------------------------------------------------------------------
CREATE TABLE identities (
    user_id        UUID  PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    first_name_enc BYTEA NOT NULL,
    last_name_enc  BYTEA NOT NULL,
    email_enc      BYTEA NOT NULL,
    phone_enc      BYTEA NOT NULL,
    birth_date_enc BYTEA NOT NULL
);

-- ---------------------------------------------------------------------
-- consents : historique des réponses. Une ligne par réponse.
-- Changer d'avis ajoute une ligne : on garde la preuve de chaque choix.
-- ---------------------------------------------------------------------
CREATE TYPE consent_type AS ENUM ('PERSONAL_DATA', 'HEALTH_DATA', 'NOTIFICATIONS');

CREATE TABLE consents (
    id           BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    consent_type consent_type NOT NULL,
    -- NOT NULL et sans DEFAULT : un accord n'est jamais supposé.
    granted      BOOLEAN      NOT NULL,
    -- Version du texte réellement affiché à l'utilisatrice.
    text_version TEXT         NOT NULL CHECK (btrim(text_version) <> ''),
    recorded_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX consents_latest_idx ON consents (user_id, consent_type, id DESC);

-- Réponse en vigueur. L'absence de ligne signifie « pas d'accord ».
CREATE VIEW current_consents WITH (security_invoker = true) AS
SELECT DISTINCT ON (user_id, consent_type)
       user_id, consent_type, granted, text_version, recorded_at
FROM consents
ORDER BY user_id, consent_type, id DESC;

COMMIT;
