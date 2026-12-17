# Modèle conceptuel des données (MCD)

Les 21 tables et leurs liens, sans les clés ni les types, qui sont dans le
[MLD](MLD.md). Les 5 tables d'association représentent les champs à choix multiples
([pourquoi ce choix](justification_associations.md)).

```mermaid
erDiagram
    users ||--|| identities : "est identifiée par"
    users |o--o{ consents : "donne"
    staff |o--o{ kb_items : "relit"
    kb_items |o--o{ kb_items : "remplace"
    organisations ||--o{ organisation_languages : "parle"
    users ||--o| health_profiles : "déclare"
    health_profiles ||--o{ health_profile_treatments : "comprend"
    users ||--o{ health_checkins : "remplit"
    health_checkins ||--o{ checkin_side_effects : "signale"
    users ||--o{ chat_sessions : "ouvre"
    chat_sessions ||--o{ messages : "contient"
    kb_items |o--o{ messages : "est citée par"
    users |o--o{ safety_events : "est concernée par"
    chat_sessions |o--o{ safety_events : "déclenche"
    staff |o--o{ safety_events : "traite"
    organisations |o--o{ safety_events : "accueille"
    users ||--o{ game_attempts : "joue"
    game_modules ||--o{ game_attempts : "est tenté par"
    users ||--o{ survey_responses : "répond"
    consents ||--o{ survey_responses : "autorise"
    survey_responses ||--o{ survey_unmet_needs : "cite un besoin"
    survey_responses ||--o{ survey_support_sources : "cite un soutien"
    users |o--o{ data_requests : "demande"
    staff |o--o{ data_requests : "traite"
    staff ||--o{ access_log : "laisse une trace"
```

## Lire les liens

| Symbole | Signification |
|---|---|
| `\|\|` | exactement un |
| `\|o` | zéro ou un : le lien est facultatif, ou vidé quand le parent disparaît |
| `o{` | zéro, un ou plusieurs |

## Groupes de tables

| Groupe | Tables |
|---|---|
| Compte et preuves | `users`, `identities`, `consents`, `data_requests` |
| Santé | `health_profiles`, `health_profile_treatments`, `health_checkins`, `checkin_side_effects` |
| Conversation et sécurité | `chat_sessions`, `messages`, `safety_events` |
| Jeu et enquête | `game_modules`, `game_attempts`, `survey_responses`, `survey_unmet_needs`, `survey_support_sources` |
| Équipe et contenus | `staff`, `kb_items`, `organisations`, `organisation_languages`, `access_log` |

## Règles importantes

- `user_pid` est la seule clé qui relie les données d'une personne. Son téléphone et
  son nom ne sont que dans `identities`, chiffrés.
- Une utilisatrice a au plus un consentement actif par finalité ; les anciens restent.
- Les tables de santé ne se lisent qu'avec le consentement `Health data` actif.
- `access_log` n'accepte que des ajouts.

## Remarque

Le cahier des charges note le lien `kb_items` → `kb_items` « 0..1-1 », mais ne demande
pas de contrainte `UNIQUE` sur `superseded_by`. La base accepte donc que deux fiches
soient remplacées par la même, ce qui permet de les fusionner.
