# CHIFAA — Base de données

Base PostgreSQL 16 et données **fictives** du projet CHIFAA (application
d'accompagnement des femmes touchées par le cancer du sein).

> Toutes les données de ce dossier sont fictives. Aucune donnée réelle de patiente.

## Arborescence

```
database/
├── docker-compose.yml   # PostgreSQL 16 pour toute l'équipe
├── .env.example         # Variables à copier dans .env (jamais commité)
├── sql/
│   ├── 01_schema.sql    # Les 21 tables, les index et les descriptions
│   ├── 02_security.sql  # Chiffrement, consentements, inscription, connexion
│   └── 03_rules.sql     # Triggers, vues, fonctions et droits
├── tests/               # 01_registration.sql et 02_rules.sql
├── seed/                # Génération des données fictives (Python)
└── docs/                # MCD, MLD, justifications, dictionnaire des données
```

## Démarrage rapide

```bash
cd database
cp .env.example .env      # puis modifier les valeurs dans .env
docker compose up -d      # lance PostgreSQL 16
```

Au **premier** démarrage (volume vide), les scripts `sql/*.sql` sont appliqués
automatiquement dans l'ordre alphabétique. Après une modification de ces scripts,
il faut recréer la base (**toutes ses données sont effacées**) :

```bash
docker compose down -v
docker compose up -d
```

Pour la remplir, voir [seed/README.md](seed/README.md) :

```bash
pip install -r seed/requirements.txt
python seed/generate_seed.py
```

## Lancer les tests

```bash
docker compose exec db sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -f /tests/01_registration.sql'
docker compose exec db sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -f /tests/02_rules.sql'
```

Chaque script affiche `TESTS OK` et n'enregistre rien. Seuls les compteurs des
identifiants avancent, car PostgreSQL ne les annule jamais.

## Les 21 tables

| Groupe | Tables |
|---|---|
| Compte | `users` (profil pseudonyme), `identities` (téléphone et nom chiffrés), `consents` |
| Santé | `health_profiles`, `health_profile_treatments`, `health_checkins`, `checkin_side_effects` |
| Conversation | `chat_sessions`, `messages`, `safety_events` |
| Contenus et annuaire | `kb_items`, `organisations`, `organisation_languages` |
| Jeu | `game_modules`, `game_attempts` |
| Enquête | `survey_responses`, `survey_unmet_needs`, `survey_support_sources` |
| Équipe et traçabilité | `staff`, `data_requests`, `access_log` |

Documentation :
- [MCD](docs/MCD.md) et [MLD](docs/MLD.md), avec les 25 clés étrangères ;
- [justification des tables d'association](docs/justification_associations.md) ;
- [dictionnaire des données](docs/dictionnaire_donnees.md), aussi en
  [CSV](docs/dictionnaire_donnees.csv).

Les descriptions du dictionnaire viennent des `COMMENT ON` de `01_schema.sql`. Après
une modification du schéma, recréer la base puis régénérer les deux fichiers :

```bash
docker compose exec db sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -f /docs/generate_dictionary.sql'
```

## Utiliser la base depuis le serveur

L'application Android ne se connecte **jamais** à PostgreSQL : elle passe par le serveur,
en HTTPS. Le serveur utilise un compte rattaché au rôle `chifaa_app`, jamais le compte
administrateur, qui n'est soumis à aucune des protections ci-dessous.

À chaque connexion, il fournit d'abord la clé (32 caractères minimum), en paramètre pour
qu'elle n'apparaisse pas dans les journaux :

```sql
SELECT set_config('app.encryption_key', $1, false);
```

**Si la clé est perdue, les identités deviennent illisibles.**

| Fonction | Rôle |
|---|---|
| `register_user(...)` | Crée le compte, l'identité et les consentements, ou rien |
| `find_login(téléphone)` | Retrouve un compte ; numéro au format international (`+216…`) |
| `has_consent`, `give_consent`, `withdraw_consent` | Lit, donne ou retire un consentement |
| `get_health_profile`, `save_health_profile` | Lit ou remplace le parcours de soins |
| `get_checkins`, `add_checkin` | Lit les bilans ou en ajoute un |
| `export_my_data` | Toutes les données d'une personne, en JSON |
| `delete_account` | Enregistre la demande, puis supprime le compte |
| `new_kb_version` | Copie une fiche en brouillon, avec une nouvelle version |
| `log_access` | Ajoute une ligne au journal d'accès |

| Vue | Contenu |
|---|---|
| `visible_kb_items` | Fiches approuvées et non expirées |
| `safety_queue` | Alertes triées par gravité, avec le délai de résolution |
| `stale_organisations` | Services non vérifiés depuis plus de 12 mois |
| `dashboard_stats` | Indicateurs sans aucun groupe de moins de 5 personnes |

## Règles garanties par la base

- **Santé** : lecture et écriture refusées sans consentement `Health data` actif. Après
  un retrait, les données sont conservées mais illisibles ; un nouvel accord les rouvre.
  Elles s'effacent avec la suppression du compte.
- **Suppression d'un compte** : les données personnelles partent ; consentements, alertes
  et demandes restent, avec `user_pid` vide.
- **Journal d'accès** : ajout seul.
- **Équipe** : un compte se désactive (`active = FALSE`), il ne se supprime pas.
- **Fiches** : seul un brouillon se modifie ; une fiche approuvée porte sa date de revue
  et son relecteur.

Ce que le **serveur** doit vérifier lui-même :
- le rôle de la personne connectée, avant chaque requête ;
- qu'une utilisatrice ne demande que ses propres données ;
- l'appel à `log_access` quand l'équipe consulte une donnée sensible ;
- que le consentement joint à une réponse d'enquête est un accord `Survey` actif de la
  même personne ;
- le passage de l'ancienne fiche en `Retired` quand sa nouvelle version est approuvée.

## À vérifier contre le catalogue v0.5

Les valeurs de `care_phase` (AT-007), `trigger_type` (AT-022), `service_type` (AT-032),
`source_type` (AT-044) et `side_effect` (AT-073) sont provisoires. Elles sont signalées
par `TODO` dans `01_schema.sql`. Les références « à compléter » du dictionnaire viennent
aussi de ce catalogue.

## Limites

`request_id` (`REQ-###`) limite la base à 999 demandes, `content_id` à 9 999 fiches et
`consent_id` à 99 999 consentements : ces formats viennent du cahier des charges.

## Conventions

- Dates et heures en UTC (`TIMESTAMPTZ`), format ISO 8601.
- Noms de tables et de colonnes en anglais (catalogue v0.5), commentaires SQL en français.
- Aucun secret dans le dépôt : seul `.env.example` est versionné.
