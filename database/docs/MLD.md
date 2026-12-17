# Modèle logique des données (MLD)

21 tables et 25 clés étrangères, conformes à `sql/01_schema.sql`. Le détail de
chaque colonne est dans le [dictionnaire des données](dictionnaire_donnees.md).

```mermaid
erDiagram
    users {
        UUID user_pid PK
        VARCHAR(10) age_band
        CHAR(5) governorate
        VARCHAR(10) preferred_language
        VARCHAR(10) access_channel
        BOOLEAN age_confirmed_18plus
        DATE registration_date
        DATE last_active_date
    }
    identities {
        UUID identity_record_id PK
        UUID user_pid UK, FK
        BYTEA phone_number_enc
        CHAR(64) phone_hash UK
        BYTEA display_name_enc
        TIMESTAMPTZ created_at
    }
    consents {
        VARCHAR(8) consent_id PK
        UUID user_pid FK
        VARCHAR(25) consent_purpose
        VARCHAR(10) consent_version
        VARCHAR(10) consent_status
        TIMESTAMPTZ given_at
        TIMESTAMPTZ withdrawn_at
        VARCHAR(20) capture_method
    }
    staff {
        VARCHAR(10) staff_id PK
        VARCHAR(100) login UK
        VARCHAR(255) password_hash
        VARCHAR(20) role
        BOOLEAN mfa_enabled
        BOOLEAN active
        TIMESTAMPTZ created_at
    }
    kb_items {
        VARCHAR(7) content_id PK
        VARCHAR(10) clinical_reviewer FK
        VARCHAR(7) superseded_by FK
        VARCHAR(200) title
        VARCHAR(50) topic
        TEXT content_text
        VARCHAR(10) language
        VARCHAR(25) source_type
        TEXT source_reference
        VARCHAR(20) evidence_level
        VARCHAR(20) local_applicability
        VARCHAR(10) content_version
        VARCHAR(20) approval_status
        DATE review_date
        DATE expiry_date
        BOOLEAN is_fictional
    }
    organisations {
        VARCHAR(7) org_id PK
        VARCHAR(200) org_name
        VARCHAR(30) service_type
        CHAR(5) governorate
        VARCHAR(20) contact_phone
        TEXT address
        VARCHAR(20) cost
        DATE verified_date
        VARCHAR(25) verification_method
    }
    organisation_languages {
        VARCHAR(7) org_id PK, FK
        VARCHAR(10) language PK
    }
    health_profiles {
        UUID user_pid PK, FK
        VARCHAR(25) cancer_type
        VARCHAR(30) care_phase
        VARCHAR(10) diagnosis_period_band
        SMALLINT diagnosis_year
        VARCHAR(20) facility_type
        BOOLEAN fertility_info_interest
        VARCHAR(10) health_consent_version
        TIMESTAMPTZ updated_at
    }
    health_profile_treatments {
        UUID user_pid PK, FK
        VARCHAR(20) treatment_type PK
    }
    health_checkins {
        UUID checkin_id PK
        UUID user_pid FK
        DATE checkin_date
    }
    checkin_side_effects {
        UUID checkin_id PK, FK
        VARCHAR(25) side_effect PK
    }
    chat_sessions {
        UUID session_id PK
        UUID user_pid FK
        VARCHAR(10) channel
        TIMESTAMPTZ started_at
        TIMESTAMPTZ ended_at
    }
    messages {
        UUID message_id PK
        UUID session_id FK
        VARCHAR(7) content_id FK
        VARCHAR(15) sender_role
        TIMESTAMPTZ message_timestamp
        TEXT message_text
        VARCHAR(10) detected_language
        VARCHAR(50) topic_tag
        BOOLEAN distress_flag
        BOOLEAN rephrase_flag
        BOOLEAN error_flag
        INTEGER response_latency_ms
        VARCHAR(12) kb_version
        SMALLINT user_feedback
    }
    safety_events {
        UUID event_id PK
        UUID user_pid FK
        UUID session_id FK
        VARCHAR(10) reviewer_id FK
        VARCHAR(7) org_id FK
        VARCHAR(30) trigger_type
        VARCHAR(10) severity
        VARCHAR(20) action_taken
        VARCHAR(12) event_status
        TIMESTAMPTZ flagged_at
        TIMESTAMPTZ resolved_at
        VARCHAR(10) referral_outcome
    }
    game_modules {
        VARCHAR(5) module_id PK
        VARCHAR(200) title
        VARCHAR(50) topic
        BOOLEAN active
    }
    game_attempts {
        UUID attempt_id PK
        UUID user_pid FK
        VARCHAR(5) module_id FK
        SMALLINT attempt_number
        SMALLINT pre_score
        SMALLINT quiz_score
        VARCHAR(10) completion_status
        TIMESTAMPTZ completed_at
    }
    survey_responses {
        UUID response_id PK
        UUID user_pid FK
        VARCHAR(8) consent_id FK
        VARCHAR(5) survey_wave
        DATE survey_date
        VARCHAR(10) time_since_diagnosis_band
        NUMERIC quality_of_life_score
        SMALLINT chifaa_satisfaction
        TEXT open_comments
    }
    survey_unmet_needs {
        UUID response_id PK, FK
        VARCHAR(15) need PK
    }
    survey_support_sources {
        UUID response_id PK, FK
        VARCHAR(15) source PK
    }
    data_requests {
        VARCHAR(7) request_id PK
        UUID user_pid FK
        VARCHAR(10) handled_by FK
        VARCHAR(25) record_type
        DATE received_at
        DATE closed_at
        TEXT outcome
        BOOLEAN inpdp_notified
    }
    access_log {
        UUID log_id PK
        VARCHAR(10) staff_id FK
        VARCHAR(50) table_name
        VARCHAR(50) record_ref
        VARCHAR(10) action
        VARCHAR(20) purpose
        TIMESTAMPTZ accessed_at
    }
    users ||--|| identities : "user_pid"
    users |o--o{ consents : "user_pid"
    staff |o--o{ kb_items : "clinical_reviewer"
    kb_items |o--o{ kb_items : "superseded_by"
    organisations ||--o{ organisation_languages : "org_id"
    users ||--o| health_profiles : "user_pid"
    health_profiles ||--o{ health_profile_treatments : "user_pid"
    users ||--o{ health_checkins : "user_pid"
    health_checkins ||--o{ checkin_side_effects : "checkin_id"
    users ||--o{ chat_sessions : "user_pid"
    chat_sessions ||--o{ messages : "session_id"
    kb_items |o--o{ messages : "content_id"
    users |o--o{ safety_events : "user_pid"
    chat_sessions |o--o{ safety_events : "session_id"
    staff |o--o{ safety_events : "reviewer_id"
    organisations |o--o{ safety_events : "org_id"
    users ||--o{ game_attempts : "user_pid"
    game_modules ||--o{ game_attempts : "module_id"
    users ||--o{ survey_responses : "user_pid"
    consents ||--o{ survey_responses : "consent_id"
    survey_responses ||--o{ survey_unmet_needs : "response_id"
    survey_responses ||--o{ survey_support_sources : "response_id"
    users |o--o{ data_requests : "user_pid"
    staff |o--o{ data_requests : "handled_by"
    staff ||--o{ access_log : "staff_id"
```

Mermaid n'accepte pas la virgule dans un type : `quality_of_life_score` est un
`NUMERIC(5,2)`.

## Lire les liens

| Symbole | Signification |
|---|---|
| `\|\|` | exactement un |
| `\|o` | zéro ou un : le lien est facultatif, ou vidé quand le parent disparaît |
| `o{` | zéro, un ou plusieurs |

## Les 25 clés étrangères

| N° | Table enfant | Clé étrangère | Table parente (PK) | Cardinalité | À la suppression du parent |
|---|---|---|---|---|---|
| 1 | `identities` | `user_pid` | `users` (`user_pid`) | 1-1 | CASCADE |
| 2 | `consents` | `user_pid` | `users` (`user_pid`) | 1-N | SET NULL |
| 3 | `kb_items` | `clinical_reviewer` | `staff` (`staff_id`) | 1-N | RESTRICT |
| 4 | `kb_items` | `superseded_by` | `kb_items` (`content_id`) | 0..1-1 | SET NULL |
| 5 | `organisation_languages` | `org_id` | `organisations` (`org_id`) | 1-N | CASCADE |
| 6 | `health_profiles` | `user_pid` | `users` (`user_pid`) | 1-0..1 | CASCADE |
| 7 | `health_profile_treatments` | `user_pid` | `health_profiles` (`user_pid`) | 1-N | CASCADE |
| 8 | `health_checkins` | `user_pid` | `users` (`user_pid`) | 1-N | CASCADE |
| 9 | `checkin_side_effects` | `checkin_id` | `health_checkins` (`checkin_id`) | 1-N | CASCADE |
| 10 | `chat_sessions` | `user_pid` | `users` (`user_pid`) | 1-N | CASCADE |
| 11 | `messages` | `session_id` | `chat_sessions` (`session_id`) | 1-N | CASCADE |
| 12 | `messages` | `content_id` | `kb_items` (`content_id`) | 0..1-N | SET NULL |
| 13 | `safety_events` | `user_pid` | `users` (`user_pid`) | 1-N | SET NULL |
| 14 | `safety_events` | `session_id` | `chat_sessions` (`session_id`) | 1-N | SET NULL |
| 15 | `safety_events` | `reviewer_id` | `staff` (`staff_id`) | 1-N | RESTRICT |
| 16 | `safety_events` | `org_id` | `organisations` (`org_id`) | 0..1-N | SET NULL |
| 17 | `game_attempts` | `user_pid` | `users` (`user_pid`) | 1-N | CASCADE |
| 18 | `game_attempts` | `module_id` | `game_modules` (`module_id`) | 1-N | RESTRICT |
| 19 | `survey_responses` | `user_pid` | `users` (`user_pid`) | 1-N | CASCADE |
| 20 | `survey_responses` | `consent_id` | `consents` (`consent_id`) | 1-N | RESTRICT |
| 21 | `survey_unmet_needs` | `response_id` | `survey_responses` (`response_id`) | 1-N | CASCADE |
| 22 | `survey_support_sources` | `response_id` | `survey_responses` (`response_id`) | 1-N | CASCADE |
| 23 | `data_requests` | `user_pid` | `users` (`user_pid`) | 1-N | SET NULL |
| 24 | `data_requests` | `handled_by` | `staff` (`staff_id`) | 1-N | RESTRICT |
| 25 | `access_log` | `staff_id` | `staff` (`staff_id`) | 1-N | RESTRICT |

Soit 12 `CASCADE`, 7 `SET NULL` et 6 `RESTRICT` :

- **CASCADE** : les données personnelles partent avec le compte, et les tables
  d'association avec leur parent ;
- **SET NULL** : les preuves (`consents`, `safety_events`, `data_requests`) restent,
  sans lien vers la personne ;
- **RESTRICT** : on ne supprime pas un élément dont la trace est nécessaire, comme un
  membre de l'équipe ou un consentement à l'enquête.

## Clés primaires composées

| Table | Clé primaire |
|---|---|
| `health_profile_treatments` | (`user_pid`, `treatment_type`) |
| `checkin_side_effects` | (`checkin_id`, `side_effect`) |
| `organisation_languages` | (`org_id`, `language`) |
| `survey_unmet_needs` | (`response_id`, `need`) |
| `survey_support_sources` | (`response_id`, `source`) |
