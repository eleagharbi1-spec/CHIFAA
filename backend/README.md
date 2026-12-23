# CHIFAA — API

API REST de l'application mobile et du back-office. Spring Boot 4, Java 21, PostgreSQL 16.

> Données fictives uniquement. L'API ne pose aucun diagnostic et n'indique aucune posologie.

## Lancer l'API

Prérequis : Java 21 ou plus, et la base démarrée (voir [database/README.md](../database/README.md)).

**1. Créer le compte de connexion de l'API** (une seule fois par base). Il est rattaché au
rôle `chifaa_app` : jamais le compte administrateur.

```bash
cd database
docker compose exec -T db sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -v pw="UN_MOT_DE_PASSE"' \
    < ../backend/scripts/create_api_login.sql
```

**2. Définir les variables** listées dans [.env.example](.env.example). `APP_ENCRYPTION_KEY`
doit être **la même** que celle utilisée pour le seed. Sous PowerShell :

```powershell
$env:DB_PASSWORD="UN_MOT_DE_PASSE"; $env:APP_ENCRYPTION_KEY="..."; $env:JWT_SECRET="..."; $env:OTP_EXPOSE_CODE="true"
```

**3. Démarrer :**

```bash
cd backend
./mvnw spring-boot:run        # Windows : mvnw.cmd spring-boot:run
```

Documentation interactive : <http://localhost:8080/swagger-ui.html> (bouton « Authorize »
pour coller un jeton). Le fichier [docs/openapi.json](docs/openapi.json) en est une copie.

## Tests

```bash
./mvnw test
```

Il faut **Docker** en marche : les tests d'intégration (`*IT`) créent une base PostgreSQL
avec les scripts de `database/sql`, puis appellent l'API connectée avec les droits réels de
`chifaa_app`. Ils couvrent les règles de consentement, les droits par rôle, l'inscription,
la détresse dans le chat et la suppression de compte.

## Authentification

| Qui | Route | Jeton |
|---|---|---|
| Utilisatrice | `POST /api/v1/auth/otp` puis `/register` ou `/login` | 1 h, rôle `USER` |
| Équipe | `POST /api/v1/staff/auth/login` (mot de passe bcrypt) | 30 min, rôle de `staff.role` |

- Le **SMS est simulé** : avec `OTP_EXPOSE_CODE=true`, le code est renvoyé dans la réponse.
  Il vaut `false` par défaut.
- Un code sert une fois, expire après 5 minutes et tombe après 5 essais faux. Un numéro ne
  peut pas demander plus de 5 codes par heure.
- Le jeton ne contient que le `user_pid` ou le `staff_id`, jamais le téléphone.
- Un compte de l'équipe désactivé perd l'accès à la requête suivante.

## Routes

| Module | Routes | Rôle |
|---|---|---|
| M2, M7 | `/api/v1/me/profile`, `/me/consents/{service\|health\|survey}`, `/me/export`, `/me/deletion-request` | Utilisatrice |
| M3 | `/api/v1/me/health/profile`, `/me/health/checkins` | Utilisatrice + consentement santé |
| M4 | `/api/v1/kb`, `/kb/topics`, `/kb/{id}` | Public (fiches visibles seulement) |
| M5 | `/api/v1/chat/sessions`, `/chat/sessions/{id}/messages`, `/chat/messages/{id}/feedback` | Utilisatrice |
| M6 | `/api/v1/organisations`, `/organisations/{id}`, `/help-resources` | Public |
| B2 | `/api/v1/staff/kb` (brouillons, versions), `/staff/kb/{id}/review` | Équipe contenu, relecteur clinique |
| B3 | `/api/v1/staff/safety-events` | Référent sécurité |
| B4 | `/api/v1/staff/organisations`, `/staff/organisations/stale` | Équipe contenu |
| B5 | `/api/v1/staff/data-requests` | Responsable des données |
| B6, B7 | `/api/v1/staff/access-log`, `/staff/dashboard` | Responsable des données, Admin |
| Comptes | `/api/v1/staff/accounts` | Admin |

Une utilisatrice n'agit que sur ses propres données : aucune route `/me` ou `/chat` ne prend
de `user_pid` en paramètre. La conversation d'une autre personne renvoie 404.

## Compagnon (M5, version de base)

Pour chaque message, dans cet ordre :

1. **Détresse** : un mot-clé de la liste affiche les ressources d'aide et crée un événement
   de sécurité (`Keyword match`, gravité `High`) dans la file B3.
2. **Diagnostic ou posologie** : réponse type qui oriente vers l'équipe soignante.
3. Sinon, la fiche visible la plus proche dans la langue du message, ou une invitation à
   consulter l'annuaire.

La langue est détectée simplement (alphabet et quelques mots de darija).

## À compléter par l'équipe CHIFAA

Dans [application.yml](src/main/resources/application.yml) :

- `chifaa.chat.distress-keywords` : liste **provisoire**, à remplacer par celle de l'encadrant ;
- `chifaa.chat.help-resources` : **vide** tant que l'équipe CHIFAA n'a pas fourni les
  ressources et numéros. Les étudiants n'en inventent pas.
- Les textes des réponses types ([ChatTexts.java](src/main/java/tn/chifaa/api/chat/ChatTexts.java))
  sont provisoires et doivent être relus.

## Pas encore fait

- Double authentification de l'équipe (`staff.mfa_enabled`).
- HTTPS : à mettre en place devant l'API (proxy inverse) pour tout déploiement.
- Évaluation des réponses du compagnon par le relecteur clinique.
- Module M8 (jeu) et M9 (enquête).
