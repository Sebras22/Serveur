# FamilyTreeBack

API REST de l'application d'arbres généalogiques (Java 21, Spring Boot 3, MySQL, Flyway).

## Lancer avec Docker

```bash
cp .env.example .env   # puis changer JWT_SECRET (32 caractères minimum)
docker compose up --build
```

| Service    | URL                                   |
|------------|---------------------------------------|
| API        | http://localhost:8080/api             |
| Swagger    | http://localhost:8080/api/swagger-ui.html |
| phpMyAdmin | http://localhost:8081                 |
| MySQL      | localhost:3307                        |

Le front se trouve dans FamilyTreeFront.

## Architecture

Le code est organisé **par fonctionnalité** (paquets `com.familytree.<fonctionnalité>`). Chaque paquet regroupe ce qui concerne un sujet : contrôleur, service, entité, repository, DTO et enums.

| Paquet | Contenu |
|---|---|
| `auth` | Inscription, connexion (e-mail / Google), jetons JWT et refresh, limitation des tentatives, utilisateur courant |
| `account` | Profil, changement de mot de passe, export et suppression du compte |
| `tree` | Arbres, droits d'accès (`Role`), appartenance |
| `member` | Membres d'un arbre et invitations |
| `share` | Partage par lien (public ou avec mot de passe), pages d'aperçu, règles de confidentialité |
| `person` | Personnes, import en masse, doublons, corbeille |
| `link` | Liens parent-enfant, couples, relations (parrain, témoin…) |
| `comment` | Commentaires sur une fiche |
| `history` | Historique des modifications |
| `gedcom` | Import / export GEDCOM |
| `mail` | Envoi d'e-mails |
| `common` | Éléments partagés : `PartialDate` (date incomplète), gestion globale des erreurs |
| `config` | Configuration Spring (sécurité, CORS, JWT) |

Convention : un type par fichier (`PersonRequest`, `PersonResponse`, `PersonRepository`…), nommé par son rôle. Pour ajouter une fonctionnalité, créer un paquet et y mettre ses classes ; les migrations de base de données restent dans `src/main/resources/db/migration`.

## Base de données

Le schéma est géré par Flyway (`src/main/resources/db/migration`). Hibernate ne fait que le valider (`ddl-auto=validate`).
Pour changer le modèle : ajouter un nouveau fichier `V<numéro suivant>__...sql`, ne jamais modifier une migration déjà appliquée.

## Sécurité

- Mots de passe hachés (BCrypt), JWT d'accès de 15 min, jeton de rafraîchissement en cookie HttpOnly (rotation, détection de réutilisation).
- Connexion Google : renseigner `GOOGLE_CLIENT_ID`.
- Limitation des tentatives de connexion et de mot de passe de partage.
- Rôles par arbre : propriétaire, éditeur, lecteur. Partage en lecture seule par lien (public ou avec mot de passe) ; personnes vivantes masquées.
- RGPD : export (`GET /api/me/export`) et suppression de compte (`DELETE /api/me`).
- En production : `COOKIE_SECURE=true` (HTTPS), `SWAGGER_ENABLED=false` si besoin, `APP_PUBLIC_URL` = URL du site.

## Fonctions principales

- Arbres, personnes (dates incomplètes), liens de parenté typés, unions, relations non familiales, jumeaux, mort-nés.
- Corbeille, historique, doublons et fusion, commentaires.
- Import / export GEDCOM, pagination (`/api/trees/{id}/persons?page=&size=`), recherche.
- Invitations par e-mail (SMTP optionnel : sinon le lien est affiché dans l'interface).
