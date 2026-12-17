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

-- ---------------------------------------------------------------------
-- Équipe, contenus et annuaire
-- ---------------------------------------------------------------------

-- Un compte n'est jamais supprimé mais désactivé (voir 03_rules.sql).
CREATE TABLE staff (
    staff_id       VARCHAR(10) PRIMARY KEY
        CHECK (staff_id ~ '^[A-Z]{2}-[0-9]{2}$'),
    login          VARCHAR(100) NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,        -- bcrypt ou Argon2, haché par le serveur
    role           VARCHAR(20) NOT NULL
        CHECK (role IN ('Data steward','Clinical reviewer','Safety reviewer',
          'Content team','Admin')),
    mfa_enabled    BOOLEAN NOT NULL DEFAULT TRUE,
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE SEQUENCE kb_seq MAXVALUE 9999;

CREATE TABLE kb_items (
    content_id          VARCHAR(7) PRIMARY KEY
        DEFAULT 'KB-' || lpad(nextval('kb_seq')::text, 4, '0')
        CHECK (content_id ~ '^KB-[0-9]{4}$'),
    clinical_reviewer   VARCHAR(10) REFERENCES staff (staff_id) ON DELETE RESTRICT,
    superseded_by       VARCHAR(7) REFERENCES kb_items (content_id) ON DELETE SET NULL,
    title               VARCHAR(200) NOT NULL,
    topic               VARCHAR(50) NOT NULL,    -- liste des sujets à fixer (Q-08)
    content_text        TEXT NOT NULL,
    language            VARCHAR(10) NOT NULL
        CHECK (language IN ('Darija','French','MSA')),
    -- TODO : vérifier ces 5 valeurs contre le catalogue v0.5 (AT-044)
    source_type         VARCHAR(25) NOT NULL
        CHECK (source_type IN ('Guideline','Peer-reviewed','Institutional',
          'Expert review','Patient organisation')),
    source_reference    TEXT NOT NULL,
    evidence_level      VARCHAR(20)
        CHECK (evidence_level IN ('High','Moderate','Low','Expert opinion')),
    local_applicability VARCHAR(20)
        CHECK (local_applicability IN ('Applies','Needs adaptation','Not applicable')),
    content_version     VARCHAR(10) NOT NULL
        CHECK (content_version ~ '^v[0-9]+\.[0-9]+$'),
    approval_status     VARCHAR(20) NOT NULL DEFAULT 'Draft'
        CHECK (approval_status IN ('Draft','Clinically approved','Retired')),
    review_date         DATE,
    expiry_date         DATE CHECK (expiry_date > review_date),
    is_fictional        BOOLEAN NOT NULL DEFAULT TRUE,
    -- Une fiche approuvée porte toujours sa date de revue et son relecteur
    CHECK (approval_status <> 'Clinically approved'
           OR (review_date IS NOT NULL AND clinical_reviewer IS NOT NULL)),
    CHECK (superseded_by <> content_id)
);

CREATE TABLE organisations (
    org_id              VARCHAR(7) PRIMARY KEY
        CHECK (org_id ~ '^ORG-[0-9]{3}$'),
    org_name            VARCHAR(200) NOT NULL,
    -- TODO : vérifier ces 9 valeurs contre le catalogue v0.5 (AT-032)
    service_type        VARCHAR(30) NOT NULL
        CHECK (service_type IN ('Oncology','Psychological','Legal','Fertility',
          'Financial','Peer support','Prosthesis & wigs','Transport',
          'CNAM assistance')),
    governorate         CHAR(5) NOT NULL
        CHECK (governorate IN (
          'TN-11','TN-12','TN-13','TN-14','TN-21','TN-22','TN-23','TN-31',
          'TN-32','TN-33','TN-34','TN-41','TN-42','TN-43','TN-51','TN-52',
          'TN-53','TN-61','TN-71','TN-72','TN-73','TN-81','TN-82','TN-83')),
    contact_phone       VARCHAR(20),
    address             TEXT,
    cost                VARCHAR(20)
        CHECK (cost IN ('Free','Covered by CNAM','Paid','Unknown')),
    verified_date       DATE NOT NULL,
    verification_method VARCHAR(25)
        CHECK (verification_method IN ('Phone call','Site visit','Partner confirmation'))
);

CREATE TABLE organisation_languages (
    org_id    VARCHAR(7) REFERENCES organisations (org_id) ON DELETE CASCADE,
    language  VARCHAR(10) CHECK (language IN ('Darija','French','MSA')),
    PRIMARY KEY (org_id, language)
);

-- ---------------------------------------------------------------------
-- Santé : lecture soumise au consentement « Health data » (voir 03_rules.sql)
-- ---------------------------------------------------------------------

CREATE TABLE health_profiles (
    user_pid                UUID PRIMARY KEY
        REFERENCES users (user_pid) ON DELETE CASCADE,
    cancer_type             VARCHAR(25)
        CHECK (cancer_type IN ('Breast','Cervical','Other','Prefer not to say')),
    -- TODO : vérifier ces 7 valeurs contre le catalogue v0.5 (AT-007)
    care_phase              VARCHAR(30)
        CHECK (care_phase IN ('Awaiting diagnosis','Newly diagnosed',
          'In active treatment','Post-treatment follow-up','Recurrence',
          'Survivorship','Prefer not to say')),
    diagnosis_period_band   VARCHAR(10)
        CHECK (diagnosis_period_band IN ('<1 yr','1–2 yrs','3–5 yrs','>5 yrs')),
    -- La limite « année en cours » change avec le temps : elle est vérifiée par
    -- un trigger (03_rules.sql), car un CHECK doit être immuable.
    diagnosis_year          SMALLINT CHECK (diagnosis_year >= 1950),
    facility_type           VARCHAR(20)
        CHECK (facility_type IN ('Public hospital','Private clinic','Abroad',
          'Prefer not to say')),
    fertility_info_interest BOOLEAN,
    health_consent_version  VARCHAR(10) NOT NULL,
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE health_profile_treatments (
    user_pid        UUID REFERENCES health_profiles (user_pid) ON DELETE CASCADE,
    treatment_type  VARCHAR(20)
        CHECK (treatment_type IN ('Surgery','Reconstruction','Chemotherapy',
          'Radiotherapy','Hormone therapy','Targeted therapy','Immunotherapy',
          'Prefer not to say')),
    PRIMARY KEY (user_pid, treatment_type)
);

CREATE TABLE health_checkins (
    checkin_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_pid      UUID NOT NULL REFERENCES users (user_pid) ON DELETE CASCADE,
    checkin_date  DATE NOT NULL
);

CREATE TABLE checkin_side_effects (
    checkin_id   UUID REFERENCES health_checkins (checkin_id) ON DELETE CASCADE,
    -- TODO : vérifier ces 11 valeurs contre le catalogue v0.5 (AT-073) et les
    -- aligner avec l'enum Java health/SideEffect.java
    side_effect  VARCHAR(25)
        CHECK (side_effect IN ('Fatigue','Nausea','Pain','Hair loss','Lymphedema',
          'Neuropathy','Hot flashes','Sleep problems','Anxiety','Low mood','Other')),
    PRIMARY KEY (checkin_id, side_effect)
);

-- ---------------------------------------------------------------------
-- Conversations et sécurité
-- ---------------------------------------------------------------------

CREATE TABLE chat_sessions (
    session_id  UUID PRIMARY KEY,
    user_pid    UUID NOT NULL REFERENCES users (user_pid) ON DELETE CASCADE,
    channel     VARCHAR(10) NOT NULL
        CHECK (channel IN ('App','Web','WhatsApp','Voice')),
    started_at  TIMESTAMPTZ NOT NULL,
    ended_at    TIMESTAMPTZ CHECK (ended_at >= started_at)
);

CREATE TABLE messages (
    message_id          UUID PRIMARY KEY,
    session_id          UUID NOT NULL
        REFERENCES chat_sessions (session_id) ON DELETE CASCADE,
    content_id          VARCHAR(7) REFERENCES kb_items (content_id) ON DELETE SET NULL,
    sender_role         VARCHAR(15) NOT NULL
        CHECK (sender_role IN ('User','AI','Human reviewer')),
    message_timestamp   TIMESTAMPTZ NOT NULL,
    message_text        TEXT NOT NULL,
    detected_language   VARCHAR(10)
        CHECK (detected_language IN ('Darija','French','MSA','Mixed')),
    topic_tag           VARCHAR(50),             -- liste des sujets à fixer (Q-08)
    distress_flag       BOOLEAN NOT NULL DEFAULT FALSE,
    rephrase_flag       BOOLEAN NOT NULL DEFAULT FALSE,
    error_flag          BOOLEAN NOT NULL DEFAULT FALSE,
    response_latency_ms INTEGER CHECK (response_latency_ms >= 0),
    kb_version          VARCHAR(12) CHECK (kb_version ~ '^KB-[0-9]{8}$'),
    user_feedback       SMALLINT CHECK (user_feedback BETWEEN 1 AND 5)
);

-- Le délai de résolution n'est pas stocké : il est calculé par la vue safety_queue.
CREATE TABLE safety_events (
    event_id          UUID PRIMARY KEY,
    user_pid          UUID REFERENCES users (user_pid) ON DELETE SET NULL,
    session_id        UUID REFERENCES chat_sessions (session_id) ON DELETE SET NULL,
    reviewer_id       VARCHAR(10) REFERENCES staff (staff_id) ON DELETE RESTRICT,
    org_id            VARCHAR(7) REFERENCES organisations (org_id) ON DELETE SET NULL,
    -- TODO : vérifier ces 7 valeurs contre le catalogue v0.5 (AT-022)
    trigger_type      VARCHAR(30) NOT NULL
        CHECK (trigger_type IN ('Keyword match','Self-harm mention',
          'Medical emergency','User request for human','Repeated distress',
          'Reviewer flag','Other')),
    severity          VARCHAR(10) NOT NULL
        CHECK (severity IN ('Low','Medium','High','Critical')),
    action_taken      VARCHAR(20)
        CHECK (action_taken IN ('Resource shared','Human contacted','Referral',
          'None needed')),
    event_status      VARCHAR(12) NOT NULL DEFAULT 'Open'
        CHECK (event_status IN ('Open','In progress','Resolved','Closed')),
    flagged_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at       TIMESTAMPTZ CHECK (resolved_at >= flagged_at),
    referral_outcome  VARCHAR(10)
        CHECK (referral_outcome IN ('Contacted','Attended','Declined','Unknown','N/A'))
);

-- ---------------------------------------------------------------------
-- Jeu éducatif et enquête
-- ---------------------------------------------------------------------

CREATE TABLE game_modules (
    module_id  VARCHAR(5) PRIMARY KEY CHECK (module_id ~ '^GM-[0-9]{2}$'),
    title      VARCHAR(200) NOT NULL,
    topic      VARCHAR(50) NOT NULL,
    active     BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE game_attempts (
    attempt_id         UUID PRIMARY KEY,
    user_pid           UUID NOT NULL REFERENCES users (user_pid) ON DELETE CASCADE,
    module_id          VARCHAR(5) NOT NULL
        REFERENCES game_modules (module_id) ON DELETE RESTRICT,
    attempt_number     SMALLINT NOT NULL CHECK (attempt_number >= 1),
    pre_score          SMALLINT CHECK (pre_score BETWEEN 0 AND 100),
    quiz_score         SMALLINT CHECK (quiz_score BETWEEN 0 AND 100),
    completion_status  VARCHAR(10) NOT NULL
        CHECK (completion_status IN ('Started','Completed')),
    completed_at       TIMESTAMPTZ,
    UNIQUE (user_pid, module_id, attempt_number),
    CHECK (completion_status <> 'Completed' OR completed_at IS NOT NULL)
);

CREATE TABLE survey_responses (
    response_id               UUID PRIMARY KEY,
    user_pid                  UUID NOT NULL REFERENCES users (user_pid) ON DELETE CASCADE,
    consent_id                VARCHAR(8) NOT NULL
        REFERENCES consents (consent_id) ON DELETE RESTRICT,
    survey_wave               VARCHAR(5) NOT NULL CHECK (survey_wave ~ '^W[0-9]+$'),
    survey_date               DATE NOT NULL,
    time_since_diagnosis_band VARCHAR(10)
        CHECK (time_since_diagnosis_band IN ('<1 yr','1–2 yrs','3–5 yrs','>5 yrs')),
    quality_of_life_score     NUMERIC(5,2),      -- outil de mesure à fixer (Q-09)
    chifaa_satisfaction       SMALLINT CHECK (chifaa_satisfaction BETWEEN 1 AND 5),
    open_comments             TEXT
);

CREATE TABLE survey_unmet_needs (
    response_id  UUID REFERENCES survey_responses (response_id) ON DELETE CASCADE,
    need         VARCHAR(15)
        CHECK (need IN ('Information','Emotional','Financial','Legal','Fertility',
          'Practical','Other')),
    PRIMARY KEY (response_id, need)
);

CREATE TABLE survey_support_sources (
    response_id  UUID REFERENCES survey_responses (response_id) ON DELETE CASCADE,
    source       VARCHAR(15)
        CHECK (source IN ('Family','Peers','Association','Clinician','Online','CHIFAA')),
    PRIMARY KEY (response_id, source)
);

-- ---------------------------------------------------------------------
-- Demandes et traçabilité
-- ---------------------------------------------------------------------

CREATE SEQUENCE request_seq MAXVALUE 999;

CREATE TABLE data_requests (
    request_id      VARCHAR(7) PRIMARY KEY
        DEFAULT 'REQ-' || lpad(nextval('request_seq')::text, 3, '0')
        CHECK (request_id ~ '^REQ-[0-9]{3}$'),
    user_pid        UUID REFERENCES users (user_pid) ON DELETE SET NULL,
    handled_by      VARCHAR(10) REFERENCES staff (staff_id) ON DELETE RESTRICT,
    record_type     VARCHAR(25) NOT NULL
        CHECK (record_type IN ('Access request','Rectification','Deletion request',
          'Consent withdrawal','Incident / breach')),
    received_at     DATE NOT NULL DEFAULT CURRENT_DATE,
    closed_at       DATE CHECK (closed_at >= received_at),
    outcome         TEXT,
    inpdp_notified  BOOLEAN NOT NULL DEFAULT FALSE
);

-- Ajout seul : modification et suppression bloquées dans 03_rules.sql.
CREATE TABLE access_log (
    log_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    staff_id     VARCHAR(10) NOT NULL REFERENCES staff (staff_id) ON DELETE RESTRICT,
    table_name   VARCHAR(50) NOT NULL,
    record_ref   VARCHAR(50) NOT NULL,           -- référence pseudonyme, jamais un nom
    action       VARCHAR(10) NOT NULL
        CHECK (action IN ('Read','Export','Edit','Delete')),
    purpose      VARCHAR(20) NOT NULL
        CHECK (purpose IN ('Safety follow-up','Support','Analysis','Maintenance',
          'Audit','Other')),
    accessed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- Index : clés étrangères sans index et recherches courantes.
-- Les clés primaires et les contraintes UNIQUE ont déjà le leur.
-- ---------------------------------------------------------------------
CREATE INDEX kb_items_reviewer_idx      ON kb_items (clinical_reviewer);
CREATE INDEX kb_items_superseded_idx    ON kb_items (superseded_by);
CREATE INDEX kb_items_search_idx        ON kb_items (topic, language);
CREATE INDEX organisations_search_idx   ON organisations (governorate, service_type);
CREATE INDEX health_checkins_user_idx   ON health_checkins (user_pid, checkin_date);
CREATE INDEX chat_sessions_user_idx     ON chat_sessions (user_pid, started_at);
CREATE INDEX messages_session_idx       ON messages (session_id, message_timestamp);
CREATE INDEX messages_content_idx       ON messages (content_id);
CREATE INDEX safety_events_user_idx     ON safety_events (user_pid);
CREATE INDEX safety_events_session_idx  ON safety_events (session_id);
CREATE INDEX safety_events_reviewer_idx ON safety_events (reviewer_id);
CREATE INDEX safety_events_org_idx      ON safety_events (org_id);
CREATE INDEX game_attempts_module_idx   ON game_attempts (module_id);
CREATE INDEX survey_responses_user_idx  ON survey_responses (user_pid);
CREATE INDEX survey_responses_consent_idx ON survey_responses (consent_id);
CREATE INDEX data_requests_user_idx     ON data_requests (user_pid);
CREATE INDEX data_requests_staff_idx    ON data_requests (handled_by);
CREATE INDEX access_log_staff_idx       ON access_log (staff_id, accessed_at);

-- ---------------------------------------------------------------------
-- Descriptions. Elles alimentent le dictionnaire (docs/generate_dictionary.sql).
-- Colonnes : « [sensibilité] description (AT-xxx si connu) ».
-- Tables   : ajouter « (DS-xx) » à la fin une fois le catalogue v0.5 disponible.
-- ---------------------------------------------------------------------
COMMENT ON TABLE users IS 'Profil pseudonyme de l''utilisatrice';
COMMENT ON TABLE identities IS 'Identifiants directs, chiffrés : seule table avec le téléphone et le nom';
COMMENT ON TABLE consents IS 'Registre des consentements, conservé comme preuve';
COMMENT ON TABLE staff IS 'Comptes de l''équipe, désactivés mais jamais supprimés';
COMMENT ON TABLE kb_items IS 'Fiches médicales validées et leurs versions';
COMMENT ON TABLE organisations IS 'Annuaire de services';
COMMENT ON TABLE organisation_languages IS 'Langues parlées par chaque service (association)';
COMMENT ON TABLE health_profiles IS 'Parcours de soins déclaré';
COMMENT ON TABLE health_profile_treatments IS 'Traitements déclarés (association)';
COMMENT ON TABLE health_checkins IS 'Bilans datés';
COMMENT ON TABLE checkin_side_effects IS 'Effets secondaires de chaque bilan (association)';
COMMENT ON TABLE chat_sessions IS 'Conversations avec le compagnon';
COMMENT ON TABLE messages IS 'Messages et réponses des conversations';
COMMENT ON TABLE safety_events IS 'Événements de sécurité, conservés pour l''audit';
COMMENT ON TABLE game_modules IS 'Modules du jeu éducatif';
COMMENT ON TABLE game_attempts IS 'Tentatives et scores du jeu';
COMMENT ON TABLE survey_responses IS 'Réponses à l''enquête';
COMMENT ON TABLE survey_unmet_needs IS 'Besoins non couverts cités dans une réponse (association)';
COMMENT ON TABLE survey_support_sources IS 'Sources de soutien citées dans une réponse (association)';
COMMENT ON TABLE data_requests IS 'Demandes des utilisatrices et incidents, conservés comme preuve';
COMMENT ON TABLE access_log IS 'Journal des accès de l''équipe aux données sensibles, en ajout seul';

COMMENT ON COLUMN users.user_pid IS '[pseudonyme] Identifiant pseudonyme, utilisé dans toutes les autres tables';
COMMENT ON COLUMN users.age_band IS '[pseudonyme] Tranche d''âge';
COMMENT ON COLUMN users.governorate IS '[pseudonyme] Gouvernorat de résidence (ISO 3166-2:TN)';
COMMENT ON COLUMN users.preferred_language IS '[pseudonyme] Langue préférée';
COMMENT ON COLUMN users.access_channel IS '[pseudonyme] Canal d''accès';
COMMENT ON COLUMN users.age_confirmed_18plus IS '[pseudonyme] Confirmation de majorité';
COMMENT ON COLUMN users.registration_date IS '[pseudonyme] Date d''inscription';
COMMENT ON COLUMN users.last_active_date IS '[pseudonyme] Dernière activité, sert au calcul de la conservation';

COMMENT ON COLUMN identities.identity_record_id IS '[technique] Identifiant de l''enregistrement';
COMMENT ON COLUMN identities.user_pid IS '[pseudonyme] Lien 1-1 avec le profil';
COMMENT ON COLUMN identities.phone_number_enc IS '[identifiante] Numéro de téléphone chiffré';
COMMENT ON COLUMN identities.phone_hash IS '[identifiante] Empreinte HMAC du numéro, pour la connexion sans déchiffrer';
COMMENT ON COLUMN identities.display_name_enc IS '[identifiante] Nom ou surnom chiffré, facultatif';
COMMENT ON COLUMN identities.created_at IS '[technique] Date de création';

COMMENT ON COLUMN consents.consent_id IS '[technique] Identifiant du consentement';
COMMENT ON COLUMN consents.user_pid IS '[pseudonyme] Personne concernée, vidé à la suppression du compte';
COMMENT ON COLUMN consents.consent_purpose IS '[pseudonyme] Finalité couverte';
COMMENT ON COLUMN consents.consent_version IS '[technique] Version du texte accepté';
COMMENT ON COLUMN consents.consent_status IS '[pseudonyme] Statut actuel';
COMMENT ON COLUMN consents.given_at IS '[pseudonyme] Date du consentement (UTC)';
COMMENT ON COLUMN consents.withdrawn_at IS '[pseudonyme] Date du retrait (UTC)';
COMMENT ON COLUMN consents.capture_method IS '[technique] Mode de recueil';

COMMENT ON COLUMN staff.staff_id IS '[technique] Code du membre de l''équipe';
COMMENT ON COLUMN staff.login IS '[technique] Identifiant de connexion';
COMMENT ON COLUMN staff.password_hash IS '[technique] Mot de passe haché (bcrypt ou Argon2)';
COMMENT ON COLUMN staff.role IS '[technique] Rôle';
COMMENT ON COLUMN staff.mfa_enabled IS '[technique] Double authentification activée';
COMMENT ON COLUMN staff.active IS '[technique] Compte actif';
COMMENT ON COLUMN staff.created_at IS '[technique] Date de création';

COMMENT ON COLUMN kb_items.content_id IS '[technique] Identifiant de la fiche';
COMMENT ON COLUMN kb_items.clinical_reviewer IS '[technique] Code du clinicien relecteur';
COMMENT ON COLUMN kb_items.superseded_by IS '[technique] Fiche qui remplace celle-ci';
COMMENT ON COLUMN kb_items.title IS '[technique] Titre';
COMMENT ON COLUMN kb_items.topic IS '[technique] Sujet, liste à fixer (Q-08)';
COMMENT ON COLUMN kb_items.content_text IS '[technique] Texte de la fiche';
COMMENT ON COLUMN kb_items.language IS '[technique] Langue de cette version';
COMMENT ON COLUMN kb_items.source_type IS '[technique] Type de source (AT-044)';
COMMENT ON COLUMN kb_items.source_reference IS '[technique] Citation ou URL de la source';
COMMENT ON COLUMN kb_items.evidence_level IS '[technique] Niveau de preuve';
COMMENT ON COLUMN kb_items.local_applicability IS '[technique] Adaptation au contexte tunisien';
COMMENT ON COLUMN kb_items.content_version IS '[technique] Version de la fiche';
COMMENT ON COLUMN kb_items.approval_status IS '[technique] Statut de validation';
COMMENT ON COLUMN kb_items.review_date IS '[technique] Date de revue';
COMMENT ON COLUMN kb_items.expiry_date IS '[technique] Date de nouvelle revue';
COMMENT ON COLUMN kb_items.is_fictional IS '[technique] Contenu fictif pour le projet';

COMMENT ON COLUMN organisations.org_id IS '[technique] Identifiant du service';
COMMENT ON COLUMN organisations.org_name IS '[technique] Nom';
COMMENT ON COLUMN organisations.service_type IS '[technique] Type de service (AT-032)';
COMMENT ON COLUMN organisations.governorate IS '[technique] Gouvernorat (ISO 3166-2:TN)';
COMMENT ON COLUMN organisations.contact_phone IS '[technique] Téléphone de l''organisation';
COMMENT ON COLUMN organisations.address IS '[technique] Adresse';
COMMENT ON COLUMN organisations.cost IS '[technique] Coût';
COMMENT ON COLUMN organisations.verified_date IS '[technique] Dernière vérification';
COMMENT ON COLUMN organisations.verification_method IS '[technique] Mode de vérification';

COMMENT ON COLUMN organisation_languages.org_id IS '[technique] Service concerné';
COMMENT ON COLUMN organisation_languages.language IS '[technique] Une langue par ligne';

COMMENT ON COLUMN health_profiles.user_pid IS '[pseudonyme] Utilisatrice, une seule fiche santé chacune';
COMMENT ON COLUMN health_profiles.cancer_type IS '[santé] Type de cancer';
COMMENT ON COLUMN health_profiles.care_phase IS '[santé] Étape du parcours (AT-007)';
COMMENT ON COLUMN health_profiles.diagnosis_period_band IS '[santé] Ancienneté du diagnostic';
COMMENT ON COLUMN health_profiles.diagnosis_year IS '[santé] Année du diagnostic, au plus l''année en cours (trigger)';
COMMENT ON COLUMN health_profiles.facility_type IS '[santé] Structure de prise en charge';
COMMENT ON COLUMN health_profiles.fertility_info_interest IS '[santé] Souhaite des informations sur la fertilité';
COMMENT ON COLUMN health_profiles.health_consent_version IS '[technique] Version du consentement santé accepté';
COMMENT ON COLUMN health_profiles.updated_at IS '[technique] Dernière mise à jour';

COMMENT ON COLUMN health_profile_treatments.user_pid IS '[pseudonyme] Fiche santé concernée';
COMMENT ON COLUMN health_profile_treatments.treatment_type IS '[santé] Un traitement par ligne';

COMMENT ON COLUMN health_checkins.checkin_id IS '[technique] Identifiant du bilan';
COMMENT ON COLUMN health_checkins.user_pid IS '[pseudonyme] Utilisatrice concernée';
COMMENT ON COLUMN health_checkins.checkin_date IS '[santé] Date du bilan';

COMMENT ON COLUMN checkin_side_effects.checkin_id IS '[technique] Bilan concerné';
COMMENT ON COLUMN checkin_side_effects.side_effect IS '[santé] Un effet secondaire par ligne (AT-073)';

COMMENT ON COLUMN chat_sessions.session_id IS '[technique] Identifiant de la conversation';
COMMENT ON COLUMN chat_sessions.user_pid IS '[pseudonyme] Utilisatrice';
COMMENT ON COLUMN chat_sessions.channel IS '[pseudonyme] Canal utilisé';
COMMENT ON COLUMN chat_sessions.started_at IS '[pseudonyme] Début de la conversation (UTC)';
COMMENT ON COLUMN chat_sessions.ended_at IS '[pseudonyme] Fin de la conversation (UTC)';

COMMENT ON COLUMN messages.message_id IS '[technique] Identifiant du message';
COMMENT ON COLUMN messages.session_id IS '[technique] Conversation';
COMMENT ON COLUMN messages.content_id IS '[technique] Fiche validée utilisée pour la réponse';
COMMENT ON COLUMN messages.sender_role IS '[technique] Auteur du message';
COMMENT ON COLUMN messages.message_timestamp IS '[pseudonyme] Horodatage (UTC)';
COMMENT ON COLUMN messages.message_text IS '[santé] Contenu du message, texte libre pouvant parler de santé';
COMMENT ON COLUMN messages.detected_language IS '[pseudonyme] Langue détectée';
COMMENT ON COLUMN messages.topic_tag IS '[santé] Sujet du message, liste à fixer (Q-08)';
COMMENT ON COLUMN messages.distress_flag IS '[santé] Détresse détectée';
COMMENT ON COLUMN messages.rephrase_flag IS '[technique] Question reformulée';
COMMENT ON COLUMN messages.error_flag IS '[technique] Échec ou délai dépassé';
COMMENT ON COLUMN messages.response_latency_ms IS '[technique] Temps de réponse en millisecondes';
COMMENT ON COLUMN messages.kb_version IS '[technique] Version de la base de contenus (KB-AAAAMMJJ)';
COMMENT ON COLUMN messages.user_feedback IS '[pseudonyme] Note de l''utilisatrice';

COMMENT ON COLUMN safety_events.event_id IS '[technique] Identifiant de l''événement';
COMMENT ON COLUMN safety_events.user_pid IS '[pseudonyme] Utilisatrice, vidé à la suppression du compte';
COMMENT ON COLUMN safety_events.session_id IS '[technique] Conversation déclencheuse';
COMMENT ON COLUMN safety_events.reviewer_id IS '[technique] Référent qui traite l''événement';
COMMENT ON COLUMN safety_events.org_id IS '[technique] Service vers lequel elle a été orientée';
COMMENT ON COLUMN safety_events.trigger_type IS '[santé] Origine de l''alerte (AT-022)';
COMMENT ON COLUMN safety_events.severity IS '[santé] Gravité';
COMMENT ON COLUMN safety_events.action_taken IS '[santé] Action menée';
COMMENT ON COLUMN safety_events.event_status IS '[technique] Statut du traitement';
COMMENT ON COLUMN safety_events.flagged_at IS '[technique] Date de l''alerte (UTC)';
COMMENT ON COLUMN safety_events.resolved_at IS '[technique] Date de résolution (UTC), remplie par un trigger';
COMMENT ON COLUMN safety_events.referral_outcome IS '[santé] Suite de l''orientation';

COMMENT ON COLUMN game_modules.module_id IS '[technique] Identifiant du module';
COMMENT ON COLUMN game_modules.title IS '[technique] Titre';
COMMENT ON COLUMN game_modules.topic IS '[technique] Sujet';
COMMENT ON COLUMN game_modules.active IS '[technique] Module proposé';

COMMENT ON COLUMN game_attempts.attempt_id IS '[technique] Identifiant de la tentative';
COMMENT ON COLUMN game_attempts.user_pid IS '[pseudonyme] Utilisatrice';
COMMENT ON COLUMN game_attempts.module_id IS '[technique] Module';
COMMENT ON COLUMN game_attempts.attempt_number IS '[pseudonyme] Numéro de la tentative';
COMMENT ON COLUMN game_attempts.pre_score IS '[pseudonyme] Score avant le module';
COMMENT ON COLUMN game_attempts.quiz_score IS '[pseudonyme] Score au quiz';
COMMENT ON COLUMN game_attempts.completion_status IS '[pseudonyme] Statut';
COMMENT ON COLUMN game_attempts.completed_at IS '[pseudonyme] Date de fin (UTC), obligatoire si terminée';

COMMENT ON COLUMN survey_responses.response_id IS '[technique] Identifiant de la réponse';
COMMENT ON COLUMN survey_responses.user_pid IS '[pseudonyme] Répondante';
COMMENT ON COLUMN survey_responses.consent_id IS '[technique] Consentement à l''enquête (Survey)';
COMMENT ON COLUMN survey_responses.survey_wave IS '[technique] Vague d''enquête';
COMMENT ON COLUMN survey_responses.survey_date IS '[pseudonyme] Date de réponse';
COMMENT ON COLUMN survey_responses.time_since_diagnosis_band IS '[santé] Ancienneté du diagnostic';
COMMENT ON COLUMN survey_responses.quality_of_life_score IS '[santé] Score de qualité de vie, outil à fixer (Q-09)';
COMMENT ON COLUMN survey_responses.chifaa_satisfaction IS '[pseudonyme] Satisfaction';
COMMENT ON COLUMN survey_responses.open_comments IS '[santé] Commentaire libre pouvant parler de santé';

COMMENT ON COLUMN survey_unmet_needs.response_id IS '[technique] Réponse concernée';
COMMENT ON COLUMN survey_unmet_needs.need IS '[santé] Un besoin non couvert par ligne';

COMMENT ON COLUMN survey_support_sources.response_id IS '[technique] Réponse concernée';
COMMENT ON COLUMN survey_support_sources.source IS '[pseudonyme] Une source de soutien par ligne';

COMMENT ON COLUMN data_requests.request_id IS '[technique] Identifiant de la demande';
COMMENT ON COLUMN data_requests.user_pid IS '[pseudonyme] Demandeuse, vidé à la suppression du compte';
COMMENT ON COLUMN data_requests.handled_by IS '[technique] Personne qui traite la demande';
COMMENT ON COLUMN data_requests.record_type IS '[pseudonyme] Type de demande ou incident';
COMMENT ON COLUMN data_requests.received_at IS '[pseudonyme] Date de réception';
COMMENT ON COLUMN data_requests.closed_at IS '[pseudonyme] Date de clôture';
COMMENT ON COLUMN data_requests.outcome IS '[pseudonyme] Suite donnée';
COMMENT ON COLUMN data_requests.inpdp_notified IS '[technique] INPDP notifiée (incidents)';

COMMENT ON COLUMN access_log.log_id IS '[technique] Identifiant de l''entrée';
COMMENT ON COLUMN access_log.staff_id IS '[technique] Personne qui a accédé';
COMMENT ON COLUMN access_log.table_name IS '[technique] Table consultée';
COMMENT ON COLUMN access_log.record_ref IS '[pseudonyme] Référence pseudonyme de l''enregistrement';
COMMENT ON COLUMN access_log.action IS '[technique] Action';
COMMENT ON COLUMN access_log.purpose IS '[technique] Motif';
COMMENT ON COLUMN access_log.accessed_at IS '[technique] Date et heure (UTC)';

COMMIT;
