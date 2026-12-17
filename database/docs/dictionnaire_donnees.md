# Dictionnaire des données

Fichier généré par `generate_dictionary.sql` : ne pas le modifier à la main.

21 tables, 143 colonnes. Sensibilité :

- **identifiante** : permet de retrouver la personne, toujours chiffrée ou hachée ;
- **santé** : information de santé, déclarée ou possible dans un texte libre ;
- **pseudonyme** : liée à une personne par `user_pid`, sans la nommer ;
- **technique** : fonctionnement, équipe ou contenu public.

« à compléter » : référence à reprendre du catalogue v0.5.

## users

Profil pseudonyme de l'utilisatrice. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `user_pid` | UUID | PK | `NOT NULL ; DEFAULT gen_random_uuid()` |  | à compléter | Identifiant pseudonyme, utilisé dans toutes les autres tables | pseudonyme |
| `age_band` | VARCHAR(10) |  | `NOT NULL` | 18–29, 30–39, 40–49, 50–59, 60+ | à compléter | Tranche d'âge | pseudonyme |
| `governorate` | CHAR(5) |  | `NOT NULL` | TN-11, TN-12, TN-13, TN-14, TN-21, TN-22, TN-23, TN-31, TN-32, TN-33, TN-34, TN-41, TN-42, TN-43, TN-51, TN-52, TN-53, TN-61, TN-71, TN-72, TN-73, TN-81, TN-82, TN-83 | à compléter | Gouvernorat de résidence (ISO 3166-2:TN) | pseudonyme |
| `preferred_language` | VARCHAR(10) |  | `NOT NULL` | Darija, French, MSA, Mixed | à compléter | Langue préférée | pseudonyme |
| `access_channel` | VARCHAR(10) |  |  | App, Web, WhatsApp, Voice | à compléter | Canal d'accès | pseudonyme |
| `age_confirmed_18plus` | BOOLEAN |  | `NOT NULL ; CHECK (age_confirmed_18plus)` |  | à compléter | Confirmation de majorité | pseudonyme |
| `registration_date` | DATE |  | `NOT NULL ; DEFAULT CURRENT_DATE ; CHECK (last_active_date >= registration_date)` |  | à compléter | Date d'inscription | pseudonyme |
| `last_active_date` | DATE |  | `CHECK (last_active_date >= registration_date)` |  | à compléter | Dernière activité, sert au calcul de la conservation | pseudonyme |

## identities

Identifiants directs, chiffrés : seule table avec le téléphone et le nom. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `identity_record_id` | UUID | PK | `NOT NULL ; DEFAULT gen_random_uuid()` |  | à compléter | Identifiant de l'enregistrement | technique |
| `user_pid` | UUID | FK → users.user_pid | `NOT NULL ; UNIQUE ; ON DELETE CASCADE` |  | à compléter | Lien 1-1 avec le profil | pseudonyme |
| `phone_number_enc` | BYTEA |  | `NOT NULL` |  | à compléter | Numéro de téléphone chiffré | identifiante |
| `phone_hash` | CHAR(64) |  | `NOT NULL ; UNIQUE` |  | à compléter | Empreinte HMAC du numéro, pour la connexion sans déchiffrer | identifiante |
| `display_name_enc` | BYTEA |  |  |  | à compléter | Nom ou surnom chiffré, facultatif | identifiante |
| `created_at` | TIMESTAMPTZ |  | `NOT NULL ; DEFAULT now()` |  | à compléter | Date de création | technique |

## consents

Registre des consentements, conservé comme preuve. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `consent_id` | VARCHAR(8) | PK | `NOT NULL ; DEFAULT ('CS-' \|\| lpad((nextval('consent_seq')), 5, '0')) ; CHECK (consent_id ~ '^CS-[0-9]{5}$')` |  | à compléter | Identifiant du consentement | technique |
| `user_pid` | UUID | FK → users.user_pid | `ON DELETE SET NULL` |  | à compléter | Personne concernée, vidé à la suppression du compte | pseudonyme |
| `consent_purpose` | VARCHAR(25) |  | `NOT NULL` | Service use, Health data, AI training reuse, Research interview, Survey, Usability test, Recording | à compléter | Finalité couverte | pseudonyme |
| `consent_version` | VARCHAR(10) |  | `NOT NULL ; CHECK (consent_version ~ '^v[0-9]+\.[0-9]+$')` |  | à compléter | Version du texte accepté | technique |
| `consent_status` | VARCHAR(10) |  | `NOT NULL ; CHECK (consent_status <> 'Withdrawn' OR withdrawn_at IS NOT NULL)` | Given, Withdrawn, Expired | à compléter | Statut actuel | pseudonyme |
| `given_at` | TIMESTAMPTZ |  | `NOT NULL ; DEFAULT now() ; CHECK (withdrawn_at >= given_at)` |  | à compléter | Date du consentement (UTC) | pseudonyme |
| `withdrawn_at` | TIMESTAMPTZ |  | `CHECK (consent_status <> 'Withdrawn' OR withdrawn_at IS NOT NULL) ; CHECK (withdrawn_at >= given_at)` |  | à compléter | Date du retrait (UTC) | pseudonyme |
| `capture_method` | VARCHAR(20) |  | `NOT NULL` | In-app, Written form, Recorded verbal | à compléter | Mode de recueil | technique |

## staff

Comptes de l'équipe, désactivés mais jamais supprimés. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `staff_id` | VARCHAR(10) | PK | `NOT NULL ; CHECK (staff_id ~ '^[A-Z]{2}-[0-9]{2}$')` |  | à compléter | Code du membre de l'équipe | technique |
| `login` | VARCHAR(100) |  | `NOT NULL ; UNIQUE` |  | à compléter | Identifiant de connexion | technique |
| `password_hash` | VARCHAR(255) |  | `NOT NULL` |  | à compléter | Mot de passe haché (bcrypt ou Argon2) | technique |
| `role` | VARCHAR(20) |  | `NOT NULL` | Data steward, Clinical reviewer, Safety reviewer, Content team, Admin | à compléter | Rôle | technique |
| `mfa_enabled` | BOOLEAN |  | `NOT NULL ; DEFAULT true` |  | à compléter | Double authentification activée | technique |
| `active` | BOOLEAN |  | `NOT NULL ; DEFAULT true` |  | à compléter | Compte actif | technique |
| `created_at` | TIMESTAMPTZ |  | `NOT NULL ; DEFAULT now()` |  | à compléter | Date de création | technique |

## kb_items

Fiches médicales validées et leurs versions. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `content_id` | VARCHAR(7) | PK | `NOT NULL ; DEFAULT ('KB-' \|\| lpad((nextval('kb_seq')), 4, '0')) ; CHECK (content_id ~ '^KB-[0-9]{4}$') ; CHECK (superseded_by <> content_id)` |  | à compléter | Identifiant de la fiche | technique |
| `clinical_reviewer` | VARCHAR(10) | FK → staff.staff_id | `ON DELETE RESTRICT ; CHECK (approval_status <> 'Clinically approved' OR review_date IS NOT NULL AND clinical_reviewer IS NOT NULL)` |  | à compléter | Code du clinicien relecteur | technique |
| `superseded_by` | VARCHAR(7) | FK → kb_items.content_id | `ON DELETE SET NULL ; CHECK (superseded_by <> content_id)` |  | à compléter | Fiche qui remplace celle-ci | technique |
| `title` | VARCHAR(200) |  | `NOT NULL` |  | à compléter | Titre | technique |
| `topic` | VARCHAR(50) |  | `NOT NULL` |  | à compléter | Sujet, liste à fixer (Q-08) | technique |
| `content_text` | TEXT |  | `NOT NULL` |  | à compléter | Texte de la fiche | technique |
| `language` | VARCHAR(10) |  | `NOT NULL` | Darija, French, MSA | à compléter | Langue de cette version | technique |
| `source_type` | VARCHAR(25) |  | `NOT NULL` | Guideline, Peer-reviewed, Institutional, Expert review, Patient organisation | AT-044 | Type de source | technique |
| `source_reference` | TEXT |  | `NOT NULL` |  | à compléter | Citation ou URL de la source | technique |
| `evidence_level` | VARCHAR(20) |  |  | High, Moderate, Low, Expert opinion | à compléter | Niveau de preuve | technique |
| `local_applicability` | VARCHAR(20) |  |  | Applies, Needs adaptation, Not applicable | à compléter | Adaptation au contexte tunisien | technique |
| `content_version` | VARCHAR(10) |  | `NOT NULL ; CHECK (content_version ~ '^v[0-9]+\.[0-9]+$')` |  | à compléter | Version de la fiche | technique |
| `approval_status` | VARCHAR(20) |  | `NOT NULL ; DEFAULT 'Draft' ; CHECK (approval_status <> 'Clinically approved' OR review_date IS NOT NULL AND clinical_reviewer IS NOT NULL)` | Draft, Clinically approved, Retired | à compléter | Statut de validation | technique |
| `review_date` | DATE |  | `CHECK (approval_status <> 'Clinically approved' OR review_date IS NOT NULL AND clinical_reviewer IS NOT NULL) ; CHECK (expiry_date > review_date)` |  | à compléter | Date de revue | technique |
| `expiry_date` | DATE |  | `CHECK (expiry_date > review_date)` |  | à compléter | Date de nouvelle revue | technique |
| `is_fictional` | BOOLEAN |  | `NOT NULL ; DEFAULT true` |  | à compléter | Contenu fictif pour le projet | technique |

## organisations

Annuaire de services. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `org_id` | VARCHAR(7) | PK | `NOT NULL ; CHECK (org_id ~ '^ORG-[0-9]{3}$')` |  | à compléter | Identifiant du service | technique |
| `org_name` | VARCHAR(200) |  | `NOT NULL` |  | à compléter | Nom | technique |
| `service_type` | VARCHAR(30) |  | `NOT NULL` | Oncology, Psychological, Legal, Fertility, Financial, Peer support, Prosthesis & wigs, Transport, CNAM assistance | AT-032 | Type de service | technique |
| `governorate` | CHAR(5) |  | `NOT NULL` | TN-11, TN-12, TN-13, TN-14, TN-21, TN-22, TN-23, TN-31, TN-32, TN-33, TN-34, TN-41, TN-42, TN-43, TN-51, TN-52, TN-53, TN-61, TN-71, TN-72, TN-73, TN-81, TN-82, TN-83 | à compléter | Gouvernorat (ISO 3166-2:TN) | technique |
| `contact_phone` | VARCHAR(20) |  |  |  | à compléter | Téléphone de l'organisation | technique |
| `address` | TEXT |  |  |  | à compléter | Adresse | technique |
| `cost` | VARCHAR(20) |  |  | Free, Covered by CNAM, Paid, Unknown | à compléter | Coût | technique |
| `verified_date` | DATE |  | `NOT NULL` |  | à compléter | Dernière vérification | technique |
| `verification_method` | VARCHAR(25) |  |  | Phone call, Site visit, Partner confirmation | à compléter | Mode de vérification | technique |

## organisation_languages

Langues parlées par chaque service (association). Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `org_id` | VARCHAR(7) | PK (1/2), FK → organisations.org_id | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Service concerné | technique |
| `language` | VARCHAR(10) | PK (2/2) | `NOT NULL` | Darija, French, MSA | à compléter | Une langue par ligne | technique |

## health_profiles

Parcours de soins déclaré. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `user_pid` | UUID | PK, FK → users.user_pid | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Utilisatrice, une seule fiche santé chacune | pseudonyme |
| `cancer_type` | VARCHAR(25) |  |  | Breast, Cervical, Other, Prefer not to say | à compléter | Type de cancer | santé |
| `care_phase` | VARCHAR(30) |  |  | Awaiting diagnosis, Newly diagnosed, In active treatment, Post-treatment follow-up, Recurrence, Survivorship, Prefer not to say | AT-007 | Étape du parcours | santé |
| `diagnosis_period_band` | VARCHAR(10) |  |  | &lt;1 yr, 1–2 yrs, 3–5 yrs, >5 yrs | à compléter | Ancienneté du diagnostic | santé |
| `diagnosis_year` | SMALLINT |  | `CHECK (diagnosis_year >= 1950)` |  | à compléter | Année du diagnostic, au plus l'année en cours (trigger) | santé |
| `facility_type` | VARCHAR(20) |  |  | Public hospital, Private clinic, Abroad, Prefer not to say | à compléter | Structure de prise en charge | santé |
| `fertility_info_interest` | BOOLEAN |  |  |  | à compléter | Souhaite des informations sur la fertilité | santé |
| `health_consent_version` | VARCHAR(10) |  | `NOT NULL` |  | à compléter | Version du consentement santé accepté | technique |
| `updated_at` | TIMESTAMPTZ |  | `NOT NULL ; DEFAULT now()` |  | à compléter | Dernière mise à jour | technique |

## health_profile_treatments

Traitements déclarés (association). Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `user_pid` | UUID | PK (1/2), FK → health_profiles.user_pid | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Fiche santé concernée | pseudonyme |
| `treatment_type` | VARCHAR(20) | PK (2/2) | `NOT NULL` | Surgery, Reconstruction, Chemotherapy, Radiotherapy, Hormone therapy, Targeted therapy, Immunotherapy, Prefer not to say | à compléter | Un traitement par ligne | santé |

## health_checkins

Bilans datés. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `checkin_id` | UUID | PK | `NOT NULL ; DEFAULT gen_random_uuid()` |  | à compléter | Identifiant du bilan | technique |
| `user_pid` | UUID | FK → users.user_pid | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Utilisatrice concernée | pseudonyme |
| `checkin_date` | DATE |  | `NOT NULL` |  | à compléter | Date du bilan | santé |

## checkin_side_effects

Effets secondaires de chaque bilan (association). Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `checkin_id` | UUID | PK (1/2), FK → health_checkins.checkin_id | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Bilan concerné | technique |
| `side_effect` | VARCHAR(25) | PK (2/2) | `NOT NULL` | Fatigue, Nausea, Pain, Hair loss, Lymphedema, Neuropathy, Hot flashes, Sleep problems, Anxiety, Low mood, Other | AT-073 | Un effet secondaire par ligne | santé |

## chat_sessions

Conversations avec le compagnon. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `session_id` | UUID | PK | `NOT NULL` |  | à compléter | Identifiant de la conversation | technique |
| `user_pid` | UUID | FK → users.user_pid | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Utilisatrice | pseudonyme |
| `channel` | VARCHAR(10) |  | `NOT NULL` | App, Web, WhatsApp, Voice | à compléter | Canal utilisé | pseudonyme |
| `started_at` | TIMESTAMPTZ |  | `NOT NULL ; CHECK (ended_at >= started_at)` |  | à compléter | Début de la conversation (UTC) | pseudonyme |
| `ended_at` | TIMESTAMPTZ |  | `CHECK (ended_at >= started_at)` |  | à compléter | Fin de la conversation (UTC) | pseudonyme |

## messages

Messages et réponses des conversations. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `message_id` | UUID | PK | `NOT NULL` |  | à compléter | Identifiant du message | technique |
| `session_id` | UUID | FK → chat_sessions.session_id | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Conversation | technique |
| `content_id` | VARCHAR(7) | FK → kb_items.content_id | `ON DELETE SET NULL` |  | à compléter | Fiche validée utilisée pour la réponse | technique |
| `sender_role` | VARCHAR(15) |  | `NOT NULL` | User, AI, Human reviewer | à compléter | Auteur du message | technique |
| `message_timestamp` | TIMESTAMPTZ |  | `NOT NULL` |  | à compléter | Horodatage (UTC) | pseudonyme |
| `message_text` | TEXT |  | `NOT NULL` |  | à compléter | Contenu du message, texte libre pouvant parler de santé | santé |
| `detected_language` | VARCHAR(10) |  |  | Darija, French, MSA, Mixed | à compléter | Langue détectée | pseudonyme |
| `topic_tag` | VARCHAR(50) |  |  |  | à compléter | Sujet du message, liste à fixer (Q-08) | santé |
| `distress_flag` | BOOLEAN |  | `NOT NULL ; DEFAULT false` |  | à compléter | Détresse détectée | santé |
| `rephrase_flag` | BOOLEAN |  | `NOT NULL ; DEFAULT false` |  | à compléter | Question reformulée | technique |
| `error_flag` | BOOLEAN |  | `NOT NULL ; DEFAULT false` |  | à compléter | Échec ou délai dépassé | technique |
| `response_latency_ms` | INTEGER |  | `CHECK (response_latency_ms >= 0)` |  | à compléter | Temps de réponse en millisecondes | technique |
| `kb_version` | VARCHAR(12) |  | `CHECK (kb_version ~ '^KB-[0-9]{8}$')` |  | à compléter | Version de la base de contenus (KB-AAAAMMJJ) | technique |
| `user_feedback` | SMALLINT |  | `CHECK (user_feedback >= 1 AND user_feedback <= 5)` |  | à compléter | Note de l'utilisatrice | pseudonyme |

## safety_events

Événements de sécurité, conservés pour l'audit. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `event_id` | UUID | PK | `NOT NULL` |  | à compléter | Identifiant de l'événement | technique |
| `user_pid` | UUID | FK → users.user_pid | `ON DELETE SET NULL` |  | à compléter | Utilisatrice, vidé à la suppression du compte | pseudonyme |
| `session_id` | UUID | FK → chat_sessions.session_id | `ON DELETE SET NULL` |  | à compléter | Conversation déclencheuse | technique |
| `reviewer_id` | VARCHAR(10) | FK → staff.staff_id | `ON DELETE RESTRICT` |  | à compléter | Référent qui traite l'événement | technique |
| `org_id` | VARCHAR(7) | FK → organisations.org_id | `ON DELETE SET NULL` |  | à compléter | Service vers lequel elle a été orientée | technique |
| `trigger_type` | VARCHAR(30) |  | `NOT NULL` | Keyword match, Self-harm mention, Medical emergency, User request for human, Repeated distress, Reviewer flag, Other | AT-022 | Origine de l'alerte | santé |
| `severity` | VARCHAR(10) |  | `NOT NULL` | Low, Medium, High, Critical | à compléter | Gravité | santé |
| `action_taken` | VARCHAR(20) |  |  | Resource shared, Human contacted, Referral, None needed | à compléter | Action menée | santé |
| `event_status` | VARCHAR(12) |  | `NOT NULL ; DEFAULT 'Open'` | Open, In progress, Resolved, Closed | à compléter | Statut du traitement | technique |
| `flagged_at` | TIMESTAMPTZ |  | `NOT NULL ; DEFAULT now() ; CHECK (resolved_at >= flagged_at)` |  | à compléter | Date de l'alerte (UTC) | technique |
| `resolved_at` | TIMESTAMPTZ |  | `CHECK (resolved_at >= flagged_at)` |  | à compléter | Date de résolution (UTC), remplie par un trigger | technique |
| `referral_outcome` | VARCHAR(10) |  |  | Contacted, Attended, Declined, Unknown, N/A | à compléter | Suite de l'orientation | santé |

## game_modules

Modules du jeu éducatif. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `module_id` | VARCHAR(5) | PK | `NOT NULL ; CHECK (module_id ~ '^GM-[0-9]{2}$')` |  | à compléter | Identifiant du module | technique |
| `title` | VARCHAR(200) |  | `NOT NULL` |  | à compléter | Titre | technique |
| `topic` | VARCHAR(50) |  | `NOT NULL` |  | à compléter | Sujet | technique |
| `active` | BOOLEAN |  | `NOT NULL ; DEFAULT true` |  | à compléter | Module proposé | technique |

## game_attempts

Tentatives et scores du jeu. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `attempt_id` | UUID | PK | `NOT NULL` |  | à compléter | Identifiant de la tentative | technique |
| `user_pid` | UUID | FK → users.user_pid | `NOT NULL ; UNIQUE (user_pid, module_id, attempt_number) ; ON DELETE CASCADE` |  | à compléter | Utilisatrice | pseudonyme |
| `module_id` | VARCHAR(5) | FK → game_modules.module_id | `NOT NULL ; UNIQUE (user_pid, module_id, attempt_number) ; ON DELETE RESTRICT` |  | à compléter | Module | technique |
| `attempt_number` | SMALLINT |  | `NOT NULL ; UNIQUE (user_pid, module_id, attempt_number) ; CHECK (attempt_number >= 1)` |  | à compléter | Numéro de la tentative | pseudonyme |
| `pre_score` | SMALLINT |  | `CHECK (pre_score >= 0 AND pre_score <= 100)` |  | à compléter | Score avant le module | pseudonyme |
| `quiz_score` | SMALLINT |  | `CHECK (quiz_score >= 0 AND quiz_score <= 100)` |  | à compléter | Score au quiz | pseudonyme |
| `completion_status` | VARCHAR(10) |  | `NOT NULL ; CHECK (completion_status <> 'Completed' OR completed_at IS NOT NULL)` | Started, Completed | à compléter | Statut | pseudonyme |
| `completed_at` | TIMESTAMPTZ |  | `CHECK (completion_status <> 'Completed' OR completed_at IS NOT NULL)` |  | à compléter | Date de fin (UTC), obligatoire si terminée | pseudonyme |

## survey_responses

Réponses à l'enquête. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `response_id` | UUID | PK | `NOT NULL` |  | à compléter | Identifiant de la réponse | technique |
| `user_pid` | UUID | FK → users.user_pid | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Répondante | pseudonyme |
| `consent_id` | VARCHAR(8) | FK → consents.consent_id | `NOT NULL ; ON DELETE RESTRICT` |  | à compléter | Consentement à l'enquête (Survey) | technique |
| `survey_wave` | VARCHAR(5) |  | `NOT NULL ; CHECK (survey_wave ~ '^W[0-9]+$')` |  | à compléter | Vague d'enquête | technique |
| `survey_date` | DATE |  | `NOT NULL` |  | à compléter | Date de réponse | pseudonyme |
| `time_since_diagnosis_band` | VARCHAR(10) |  |  | &lt;1 yr, 1–2 yrs, 3–5 yrs, >5 yrs | à compléter | Ancienneté du diagnostic | santé |
| `quality_of_life_score` | NUMERIC(5,2) |  |  |  | à compléter | Score de qualité de vie, outil à fixer (Q-09) | santé |
| `chifaa_satisfaction` | SMALLINT |  | `CHECK (chifaa_satisfaction >= 1 AND chifaa_satisfaction <= 5)` |  | à compléter | Satisfaction | pseudonyme |
| `open_comments` | TEXT |  |  |  | à compléter | Commentaire libre pouvant parler de santé | santé |

## survey_unmet_needs

Besoins non couverts cités dans une réponse (association). Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `response_id` | UUID | PK (1/2), FK → survey_responses.response_id | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Réponse concernée | technique |
| `need` | VARCHAR(15) | PK (2/2) | `NOT NULL` | Information, Emotional, Financial, Legal, Fertility, Practical, Other | à compléter | Un besoin non couvert par ligne | santé |

## survey_support_sources

Sources de soutien citées dans une réponse (association). Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `response_id` | UUID | PK (1/2), FK → survey_responses.response_id | `NOT NULL ; ON DELETE CASCADE` |  | à compléter | Réponse concernée | technique |
| `source` | VARCHAR(15) | PK (2/2) | `NOT NULL` | Family, Peers, Association, Clinician, Online, CHIFAA | à compléter | Une source de soutien par ligne | pseudonyme |

## data_requests

Demandes des utilisatrices et incidents, conservés comme preuve. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `request_id` | VARCHAR(7) | PK | `NOT NULL ; DEFAULT ('REQ-' \|\| lpad((nextval('request_seq')), 3, '0')) ; CHECK (request_id ~ '^REQ-[0-9]{3}$')` |  | à compléter | Identifiant de la demande | technique |
| `user_pid` | UUID | FK → users.user_pid | `ON DELETE SET NULL` |  | à compléter | Demandeuse, vidé à la suppression du compte | pseudonyme |
| `handled_by` | VARCHAR(10) | FK → staff.staff_id | `ON DELETE RESTRICT` |  | à compléter | Personne qui traite la demande | technique |
| `record_type` | VARCHAR(25) |  | `NOT NULL` | Access request, Rectification, Deletion request, Consent withdrawal, Incident / breach | à compléter | Type de demande ou incident | pseudonyme |
| `received_at` | DATE |  | `NOT NULL ; DEFAULT CURRENT_DATE ; CHECK (closed_at >= received_at)` |  | à compléter | Date de réception | pseudonyme |
| `closed_at` | DATE |  | `CHECK (closed_at >= received_at)` |  | à compléter | Date de clôture | pseudonyme |
| `outcome` | TEXT |  |  |  | à compléter | Suite donnée | pseudonyme |
| `inpdp_notified` | BOOLEAN |  | `NOT NULL ; DEFAULT false` |  | à compléter | INPDP notifiée (incidents) | technique |

## access_log

Journal des accès de l'équipe aux données sensibles, en ajout seul. Jeu de données : à compléter.

| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |
|---|---|---|---|---|---|---|---|
| `log_id` | UUID | PK | `NOT NULL ; DEFAULT gen_random_uuid()` |  | à compléter | Identifiant de l'entrée | technique |
| `staff_id` | VARCHAR(10) | FK → staff.staff_id | `NOT NULL ; ON DELETE RESTRICT` |  | à compléter | Personne qui a accédé | technique |
| `table_name` | VARCHAR(50) |  | `NOT NULL` |  | à compléter | Table consultée | technique |
| `record_ref` | VARCHAR(50) |  | `NOT NULL` |  | à compléter | Référence pseudonyme de l'enregistrement | pseudonyme |
| `action` | VARCHAR(10) |  | `NOT NULL` | Read, Export, Edit, Delete | à compléter | Action | technique |
| `purpose` | VARCHAR(20) |  | `NOT NULL` | Safety follow-up, Support, Analysis, Maintenance, Audit, Other | à compléter | Motif | technique |
| `accessed_at` | TIMESTAMPTZ |  | `NOT NULL ; DEFAULT now()` |  | à compléter | Date et heure (UTC) | technique |
