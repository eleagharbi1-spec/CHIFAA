# CHIFAA

Application mobile qui accompagne les femmes touchées par le cancer du sein : compagnon
conversationnel, fiches validées par des cliniciens, annuaire de services. Projet étudiant.

> **Données fictives uniquement.** L'application ne pose aucun diagnostic, n'indique aucune
> posologie et oriente vers un humain en cas de détresse.

## Organisation du dépôt

| Dossier | Contenu | Documentation |
|---|---|---|
| [app/](app/) | Application Android (Java) | ci-dessous |
| [backend/](backend/) | API REST Spring Boot et back-office | [backend/README.md](backend/README.md) |
| [database/](database/) | PostgreSQL 16 : schéma, règles, seed, MCD/MLD, dictionnaire | [database/README.md](database/README.md) |

## Démarrage

1. **Base** : `cd database`, copier `.env.example` en `.env`, puis `docker compose up -d`
   et remplir avec `python seed/generate_seed.py`.
2. **API** : suivre [backend/README.md](backend/README.md).
3. **Application** : ouvrir le dossier racine dans Android Studio et lancer `app`.

## Tests

| Partie | Commande | Prérequis |
|---|---|---|
| Base | voir [database/README.md](database/README.md#lancer-les-tests) | Docker |
| API | `cd backend && ./mvnw test` | Docker |
| Application | `./gradlew :app:testDebugUnitTest` et `connectedDebugAndroidTest` | SDK Android |

## Sécurité

- Aucun secret dans le dépôt : seuls les fichiers `.env.example` sont versionnés.
- Le téléphone et le nom ne sont stockés que chiffrés, dans `identities`.
- L'API se connecte avec le rôle `chifaa_app`, jamais en administrateur.
- L'application exclut ses données de la sauvegarde Android et du transfert d'appareil.
