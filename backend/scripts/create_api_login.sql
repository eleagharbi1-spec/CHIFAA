-- Crée le compte de connexion de l'API, rattaché au rôle chifaa_app.
-- Le mot de passe est passé en variable psql : il n'est jamais écrit dans le dépôt.
--
--   docker compose exec -T db sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -v pw="..."' \
--       < ../backend/scripts/create_api_login.sql
\set ON_ERROR_STOP on

SELECT format('CREATE ROLE chifaa_api LOGIN PASSWORD %L IN ROLE chifaa_app', :'pw')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'chifaa_api') \gexec

SELECT format('ALTER ROLE chifaa_api PASSWORD %L', :'pw') \gexec
