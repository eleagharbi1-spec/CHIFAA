-- =====================================================================
-- Régénère dictionnaire_donnees.csv et dictionnaire_donnees.md depuis la base.
-- Depuis le dossier database/ :
--   docker compose exec db sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -f /docs/generate_dictionary.sql'
--
-- Les descriptions viennent des COMMENT ON de sql/01_schema.sql :
--   colonne : « [sensibilité] description (AT-xxx) »
--   table   : « description (DS-xx) »
-- Ce qui manque est écrit « à compléter ». Ne pas corriger les fichiers
-- générés à la main : modifier les commentaires, puis relancer ce script.
-- =====================================================================
\set ON_ERROR_STOP on
\set QUIET on

CREATE TEMP VIEW dictionary AS
WITH constraints AS (
    -- Une ligne par contrainte et par colonne concernée
    SELECT c.conrelid, k.attnum, c.contype, c.conkey, c.confrelid, c.confdeltype,
           c.confkey, pg_get_constraintdef(c.oid, true) AS def
    FROM pg_constraint c CROSS JOIN LATERAL unnest(c.conkey) AS k (attnum)
    WHERE c.connamespace = 'public'::REGNAMESPACE
), details AS (
    SELECT conrelid, attnum,
        string_agg(CASE contype
            WHEN 'p' THEN CASE WHEN cardinality(conkey) > 1
                THEN format('PK (%s/%s)', array_position(conkey, attnum), cardinality(conkey))
                ELSE 'PK' END
            WHEN 'f' THEN format('FK → %s.%s', confrelid::REGCLASS,
                (SELECT attname FROM pg_attribute
                 WHERE attrelid = confrelid AND pg_attribute.attnum = confkey[1]))
            END, ', ' ORDER BY contype DESC) AS keys,
        string_agg(CASE
            WHEN contype = 'f' THEN 'ON DELETE ' || CASE confdeltype
                WHEN 'c' THEN 'CASCADE' WHEN 'n' THEN 'SET NULL' WHEN 'r' THEN 'RESTRICT' END
            WHEN contype = 'u' AND cardinality(conkey) = 1 THEN 'UNIQUE'
            WHEN contype = 'u' THEN def
            WHEN contype = 'c' AND def NOT LIKE '%= ANY%'
                -- Retire les conversions de type ajoutées par PostgreSQL
                THEN regexp_replace(def, '::(character varying|text|date)(\[\])?', '', 'g')
            END, ' ; ' ORDER BY contype DESC, def) AS rules,
        string_agg(CASE WHEN contype = 'c' AND def LIKE '%= ANY%' THEN
            (SELECT string_agg(m[1], ', ') FROM regexp_matches(def, '''([^'']*)''::', 'g') AS m)
            END, ', ') AS allowed_values
    FROM constraints GROUP BY conrelid, attnum
)
SELECT a.attrelid::BIGINT AS table_order, c.ordinal_position AS column_order,
       c.table_name::TEXT AS table_name, c.column_name::TEXT AS column_name,
       replace(replace(replace(upper(format_type(a.atttypid, a.atttypmod)),
           'CHARACTER VARYING', 'VARCHAR'), 'CHARACTER', 'CHAR'),
           'TIMESTAMP WITH TIME ZONE', 'TIMESTAMPTZ') AS type,
       coalesce(d.keys, '') AS keys,
       concat_ws(' ; ',
           CASE WHEN c.is_nullable = 'NO' THEN 'NOT NULL' END,
           'DEFAULT ' || regexp_replace(c.column_default,
               '::(character varying|text|regclass)', '', 'g'),
           d.rules) AS rules,
       coalesce(d.allowed_values, '') AS allowed_values,
       coalesce(substring(t.description FROM '\((DS-[0-9]{2})\)'), 'à compléter') AS dataset,
       coalesce(substring(x.description FROM '\((AT-[0-9]{3})\)'), 'à compléter') AS attribute,
       regexp_replace(regexp_replace(x.description, '^\[[^]]*\] ', ''), ' \(AT-[0-9]{3}\)', '')
           AS description,
       substring(x.description FROM '^\[([^]]*)\]') AS sensitivity,
       regexp_replace(t.description, ' \(DS-[0-9]{2}\)', '') AS table_description
FROM information_schema.columns c
JOIN information_schema.tables b USING (table_schema, table_name)
JOIN pg_attribute a ON a.attrelid = format('%I.%I', c.table_schema, c.table_name)::REGCLASS
                   AND a.attname = c.column_name
LEFT JOIN pg_description x ON x.classoid = 'pg_class'::REGCLASS
                          AND x.objoid = a.attrelid AND x.objsubid = a.attnum
LEFT JOIN pg_description t ON t.classoid = 'pg_class'::REGCLASS
                          AND t.objoid = a.attrelid AND t.objsubid = 0
LEFT JOIN details d ON d.conrelid = a.attrelid AND d.attnum = a.attnum
WHERE c.table_schema = 'public' AND b.table_type = 'BASE TABLE';

-- Une colonne sans description ou sans sensibilité connue arrête la génération.
DO $$
DECLARE v TEXT;
BEGIN
    SELECT string_agg(table_name || '.' || column_name, ', ') INTO v FROM dictionary
    WHERE description IS NULL OR table_description IS NULL OR sensitivity IS NULL
       OR sensitivity NOT IN ('identifiante', 'santé', 'pseudonyme', 'technique');
    IF v IS NOT NULL THEN
        RAISE EXCEPTION 'Commentaire absent ou mal formé : %', v;
    END IF;
END $$;

\pset format csv
\o /docs/dictionnaire_donnees.csv
SELECT table_name AS "table", column_name AS colonne, type, keys AS "clé",
       rules AS contraintes, allowed_values AS "valeurs autorisées",
       dataset AS "jeu de données", attribute AS "attribut catalogue",
       description, sensitivity AS "sensibilité"
FROM dictionary ORDER BY table_order, column_order;

\pset format unaligned
\pset tuples_only on
\o /docs/dictionnaire_donnees.md
SELECT E'# Dictionnaire des données\n\n'
    || E'Fichier généré par `generate_dictionary.sql` : ne pas le modifier à la main.\n\n'
    || count(DISTINCT table_name) || ' tables, ' || count(*) || E' colonnes. Sensibilité :\n\n'
    || E'- **identifiante** : permet de retrouver la personne, toujours chiffrée ou hachée ;\n'
    || E'- **santé** : information de santé, déclarée ou possible dans un texte libre ;\n'
    || E'- **pseudonyme** : liée à une personne par `user_pid`, sans la nommer ;\n'
    || E'- **technique** : fonctionnement, équipe ou contenu public.\n\n'
    || E'« à compléter » : référence à reprendre du catalogue v0.5.'
FROM dictionary;
SELECT E'\n## ' || table_name || E'\n\n' || min(table_description)
    || '. Jeu de données : ' || min(dataset) || E'.\n\n'
    || E'| Colonne | Type | Clé | Contraintes | Valeurs autorisées | Catalogue | Description | Sensibilité |\n'
    || E'|---|---|---|---|---|---|---|---|\n'
    || string_agg('| ' || concat_ws(' | ', '`' || column_name || '`', type, keys,
           -- Entre accents graves : sinon Markdown interprète * ou _
           CASE WHEN rules = '' THEN '' ELSE '`' || replace(rules, '|', '\|') || '`' END,
           replace(allowed_values, '<', '&lt;'), attribute, description, sensitivity) || ' |',
           E'\n' ORDER BY column_order)
FROM dictionary GROUP BY table_order, table_name ORDER BY table_order;
\o
\echo DICTIONNAIRE OK
