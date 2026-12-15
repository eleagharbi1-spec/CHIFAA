# CHIFAA — Base de données

Périmètre : base PostgreSQL 16 et données **fictives** du projet CHIFAA
(application d'accompagnement des femmes touchées par le cancer du sein).

> Toutes les données de ce dossier sont fictives. Aucune donnée réelle de patiente.

## Arborescence

```
database/
├── docker-compose.yml   # PostgreSQL 16 pour toute l'équipe
├── .env.example         # Variables à copier dans .env (jamais commité)
├── docs/                # (à venir) MCD, MLD, dictionnaire des données, justifications
├── sql/                 # Scripts de création (01_schema.sql, 02_security.sql)
├── seed/                # (à venir) Génération des données fictives (Python)
└── tests/               # Tests SQL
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

## Lancer les tests

```bash
docker compose exec db sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -f /tests/01_registration.sql'
```

Le script affiche `TESTS OK` et n'enregistre rien dans la base.

## Schéma actuel (M1 : Inscription)

> Noms **provisoires**, à comparer au catalogue v0.5.

| Table | Contenu |
|---|---|
| `users` | Compte technique : empreinte de l'e-mail, mot de passe haché |
| `identities` | Nom, prénom, e-mail, téléphone et date de naissance, tous chiffrés |
| `consents` | Historique des réponses, une ligne par réponse |
| `current_consents` (vue) | Dernière réponse pour chaque consentement |

Le serveur utilise le rôle `chifaa_app`, qui n'a aucun accès direct à `users` et
`identities`. Il passe par trois fonctions :

| Fonction | Rôle |
|---|---|
| `register_user(...)` | Crée le compte, l'identité et les 3 consentements, ou rien |
| `find_login(email)` | Retrouve un compte pour la connexion |
| `get_identity(user_id)` | Déchiffre l'identité d'une personne |

À chaque connexion, le serveur fournit d'abord la clé (32 caractères minimum), en
paramètre pour qu'elle n'apparaisse pas dans les journaux :

```sql
SELECT set_config('app.encryption_key', $1, false);
```

**Si la clé est perdue, les identités deviennent illisibles.**

La documentation complète (schéma, seed, tests) sera ajoutée à l'étape 7.

## Conventions

- Dates et heures en UTC (`TIMESTAMPTZ`), format ISO 8601.
- Noms de tables et de colonnes en anglais (catalogue v0.5), commentaires SQL en français.
- Aucun secret dans le dépôt : seul `.env.example` est versionné.
