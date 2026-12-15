# CHIFAA — Base de données

Périmètre : base PostgreSQL 16 et données **fictives** du projet CHIFAA
(application d'accompagnement des femmes touchées par le cancer du sein).

> Toutes les données de ce dossier sont fictives. Aucune donnée réelle de patiente.

## Arborescence

```
database/
├── docker-compose.yml   # PostgreSQL 16 pour toute l'équipe
├── .env.example         # Variables à copier dans .env (jamais commité)
├── docs/                # MCD, MLD, dictionnaire des données, justifications
├── sql/                 # Scripts de création (01_schema.sql, 02_security.sql)
├── seed/                # Génération des données fictives (Python)
└── tests/               # Tests SQL
```

## Démarrage rapide

```bash
cd database
cp .env.example .env      # puis modifier les valeurs dans .env
docker compose up -d      # lance PostgreSQL 16
```

Au **premier** démarrage (volume vide), les scripts `sql/*.sql` sont appliqués
automatiquement dans l'ordre alphabétique.

La documentation complète (schéma, seed, tests) sera ajoutée à l'étape 7.

## Conventions

- Dates et heures en UTC (`TIMESTAMPTZ`), format ISO 8601.
- Noms de tables et de colonnes en anglais (catalogue v0.5), commentaires SQL en français.
- Aucun secret dans le dépôt : seul `.env.example` est versionné.
