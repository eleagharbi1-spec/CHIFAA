# Données fictives

`generate_seed.py` remplit la base locale avec des données **entièrement fictives**.

## Lancer

Depuis `database/`, avec la base démarrée et le fichier `.env` rempli :

```bash
pip install -r seed/requirements.txt      # la première fois
python seed/generate_seed.py              # base vide
python seed/generate_seed.py --reset      # efface TOUT, puis recommence
```

Il faut Python 3.10 ou plus, en **64 bits**. Sous Windows, si `python` lance une
version 32 bits, utiliser `py -3.13` à la place (`py -0` montre les versions installées).

Le script se connecte toujours à `127.0.0.1`. Tout se fait en une seule transaction : en
cas d'erreur, ou si un minimum n'est pas atteint, la base ne change pas.

## Contenu

| Données | Volume |
|---|---|
| Équipe | 8 comptes, au moins un par rôle |
| Utilisatrices | 220, créées par `register_user()` |
| Fiches | 54 : 41 visibles, 4 expirées, 5 brouillons, 4 retirées |
| Services | 36, dans les 24 gouvernorats et les 9 types |
| Conversations | 340, avec plus de 1 000 messages |
| Alertes | une par message de détresse, soit environ 5 % des messages |

Le tableau affiché à la fin donne le nombre exact de lignes des 21 tables.

- Le parcours et les bilans n'existent que pour les personnes ayant un consentement santé
  actif. Les réponses à l'enquête pointent vers un vrai consentement `Survey`.
- Chaque fiche commence par « [Contenu fictif – non validé] ».
- Les numéros des services commencent par `+216 00`, qui n'est attribué à personne : le
  bouton d'appel de l'application ne dérangera donc aucun inconnu.
- Ceux des utilisatrices (`+2169…`) sont tirés au hasard et **peuvent exister**. Ne jamais
  leur envoyer de SMS ni les appeler.

## Mots de passe de l'équipe

Ils sont tirés au hasard à chaque exécution et affichés **une seule fois**, dans la
console. La base ne contient que leur hachage bcrypt. En cas d'oubli, relancer avec
`--reset`.

## Reproductibilité

Avec la même graine (42), les mêmes versions de paquets et le même jour, le contenu est
identique. Trois choses changent :

- les dates, calculées par rapport au jour d'exécution, pour qu'il y ait toujours des
  fiches expirées et des services à revérifier ;
- les identifiants créés par la base (`user_pid`, `checkin_id`), tirés au hasard ;
- les valeurs chiffrées et les mots de passe, volontairement imprévisibles.
