# Pourquoi des tables d'association ?

Cinq champs du catalogue acceptent plusieurs réponses. Le cahier des charges autorise
une table d'association ou un tableau PostgreSQL (`TEXT[]`), à condition de justifier
le choix. Nous avons choisi **une table d'association pour chacun**.

| Champ du catalogue | Table | Clé primaire |
|---|---|---|
| `treatment_types` | `health_profile_treatments` | (`user_pid`, `treatment_type`) |
| `side_effects_reported` | `checkin_side_effects` | (`checkin_id`, `side_effect`) |
| `unmet_needs` | `survey_unmet_needs` | (`response_id`, `need`) |
| `support_sources` | `survey_support_sources` | (`response_id`, `source`) |
| `service_languages` | `organisation_languages` | (`org_id`, `language`) |

## Avantages

| Critère | Table d'association | Tableau PostgreSQL |
|---|---|---|
| Valeurs autorisées | `CHECK` simple ; l'erreur vise une seule valeur | `CHECK (col <@ ARRAY[...])` ; toute la liste est refusée |
| Doublons | Impossibles grâce à la clé primaire composée | `{Pain,Pain}` est accepté sans trigger |
| Première forme normale (1FN) | Respectée : une valeur par ligne | Non respectée : plusieurs valeurs par case |
| Suppression | `ON DELETE CASCADE` depuis le parent | Automatique, dans la même ligne |
| Statistiques | `GROUP BY` direct | `unnest()` avant chaque calcul |
| Ajout d'une information | Une colonne de plus, par exemple l'intensité d'un effet | Tableau à remplacer par une table |
| Fichiers CSV du catalogue | Une valeur par ligne, lisible par tous les outils | Syntaxe `{a,b}` propre à PostgreSQL |

Exemple : compter les besoins les plus cités, sans groupe de moins de 5 personnes.

```sql
SELECT n.need, count(DISTINCT r.user_pid) AS persons
FROM survey_unmet_needs n JOIN survey_responses r USING (response_id)
GROUP BY n.need
HAVING count(DISTINCT r.user_pid) >= 5;
```

Si un fichier CSV du catalogue regroupe les valeurs dans une seule colonne,
`string_agg` les rassemble à l'export et `string_to_table` les sépare à l'import.

## Inconvénients

- **Cinq tables de plus** à créer, à documenter et à protéger.
- **Une jointure** pour relire une fiche complète. Les fonctions `get_health_profile`
  et `get_checkins` la font à la place du serveur et renvoient un tableau.
- **Plusieurs écritures** pour un enregistrement. `save_health_profile` et
  `add_checkin` les regroupent dans une seule transaction.
- **Plus de place** : la clé du parent est répétée à chaque ligne. C'est négligeable
  avec nos volumes.
- **« Aucune réponse » et « rien de coché » se ressemblent** : dans les deux cas, il n'y
  a pas de ligne. Pour un bilan, sa présence dans `health_checkins` suffit à savoir que
  la question a été posée.
- **« Prefer not to say » peut coexister avec un traitement** : la base ne l'interdit
  pas, c'est à l'application de l'empêcher.
