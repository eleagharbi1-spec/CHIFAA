\set ON_ERROR_STOP on
BEGIN;

CREATE TABLE users (
    user_pid            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    age_band            VARCHAR(10) NOT NULL
        CHECK (age_band IN ('18–29','30–39','40–49','50–59','60+')),
    governorate         CHAR(5) NOT NULL
        CHECK (governorate IN (
          'TN-11','TN-12','TN-13','TN-14','TN-21','TN-22','TN-23','TN-31',
          'TN-32','TN-33','TN-34','TN-41','TN-42','TN-43','TN-51','TN-52',
          'TN-53','TN-61','TN-71','TN-72','TN-73','TN-81','TN-82','TN-83')),
    preferred_language  VARCHAR(10) NOT NULL
        CHECK (preferred_language IN ('Darija','French','MSA','Mixed')),
    access_channel      VARCHAR(10)
        CHECK (access_channel IN ('App','Web','WhatsApp','Voice')),
    age_confirmed_18plus BOOLEAN NOT NULL CHECK (age_confirmed_18plus),
    registration_date   DATE NOT NULL DEFAULT CURRENT_DATE,
    last_active_date    DATE CHECK (last_active_date >= registration_date)
);

CREATE TABLE identities (
    identity_record_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_pid            UUID NOT NULL UNIQUE
        REFERENCES users (user_pid) ON DELETE CASCADE,
    phone_number_enc    BYTEA NOT NULL,          -- chiffré par le serveur
    phone_hash          CHAR(64) NOT NULL UNIQUE, -- HMAC-SHA256 en hexadécimal
    display_name_enc    BYTEA,                   -- facultatif
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE SEQUENCE consent_seq MAXVALUE 99999;

CREATE TABLE consents (
    consent_id       VARCHAR(8) PRIMARY KEY
        DEFAULT 'CS-' || lpad(nextval('consent_seq')::text, 5, '0')
        CHECK (consent_id ~ '^CS-[0-9]{5}$'),
    user_pid         UUID REFERENCES users (user_pid) ON DELETE SET NULL,
    consent_purpose  VARCHAR(25) NOT NULL
        CHECK (consent_purpose IN ('Service use','Health data',
          'AI training reuse','Research interview','Survey',
          'Usability test','Recording')),
    consent_version  VARCHAR(10) NOT NULL
        CHECK (consent_version ~ '^v[0-9]+\.[0-9]+$'),
    consent_status   VARCHAR(10) NOT NULL
        CHECK (consent_status IN ('Given','Withdrawn','Expired')),
    given_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    withdrawn_at     TIMESTAMPTZ CHECK (withdrawn_at >= given_at),
    capture_method   VARCHAR(20) NOT NULL
        CHECK (capture_method IN ('In-app','Written form','Recorded verbal')),
    CHECK (consent_status <> 'Withdrawn' OR withdrawn_at IS NOT NULL)
);

CREATE INDEX consents_user_idx ON consents (user_pid, consent_purpose);

COMMIT;