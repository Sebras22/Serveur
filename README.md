# Arbora Serveur

Arbora est une application de généalogie moderne pour créer, visualiser et partager un arbre familial. La version serveur est auto-hébergée : on y crée un compte, puis on construit ses arbres et on les partage avec sa famille.

## Installation

Prérequis : Node.js et Docker Desktop (lancé).

```
npm run install:server
```

Le script crée un fichier `.env` avec des mots de passe aléatoires, construit et démarre la base de données, l'API et l'interface, puis ouvre Arbora dans une fenêtre Chrome dédiée. Sous Windows, un raccourci « Arbora Serveur » est créé sur le Bureau : il démarre Docker et les conteneurs si besoin, puis ouvre la même fenêtre. Seul ce port est exposé, et uniquement sur la machine locale (`BIND_ADDRESS` dans `.env` pour changer). Le premier compte créé sert à se connecter.

- Journaux : `npm run logs`.
- Arrêt et suppression des conteneurs, données conservées : `npm run uninstall:server`. Avec `-- --remove-data`, la base est supprimée aussi.
- Pour partager des liens hors de chez vous, placez un proxy HTTPS devant l'application, puis réglez `APP_PUBLIC_URL`, `COOKIE_SECURE=true` et `TRUSTED_PROXY` dans `.env`.
- `REGISTRATION_OPEN=false` ferme les inscriptions une fois les comptes de la famille créés.

| Dossier | Rôle |
|---|---|
| [`FamilyTreeBack`](FamilyTreeBack/README.md) | L'API et la base de données |
| [`FamilyTreeFront`](FamilyTreeFront/README.md) | L'interface web |

## Fonctionnalités

- **Un arbre qui se lit d'un coup d'œil** : les générations descendent depuis les ancêtres, une échelle des années accompagne l'arbre, et les cartes dévoilent plus d'informations à mesure qu'on zoome.
- **Un arbre qui s'explore** : déplacement, zoom, vue centrée sur une personne, mini-carte, raccourcis clavier, vue en éventail des ascendants.
- **Des familles réelles** : plusieurs unions, enfants adoptés, beaux-parents, familles recomposées, jumeaux, mort-nés, parrains, marraines et témoins.
- **Des dates telles qu'on les connaît** : jour, mois ou seulement l'année, avec la mention « vers ».
- **Un coup de main pour rester juste** : les incohérences (parent plus jeune que son enfant, naissance après un décès…) sont encadrées en rouge, sans jamais bloquer la saisie.
- **Rien n'est perdu** : corbeille, historique des modifications, détection des doublons et fusion de deux fiches.
- **Des fiches complètes** : profession, biographie, sources avec niveau de fiabilité, commentaires, lien de parenté entre deux personnes.
- **Un tableau de bord** par arbre, un assistant de démarrage, la recherche de personnes.
- **Import et export GEDCOM**, le format d'échange de la généalogie.
- **Confortable partout** : thème clair ou sombre selon le navigateur, français et anglais, interface adaptée aux écrans de téléphone.

## Comptes et partage

- **Connexion** par e-mail et mot de passe, ou avec Google.
- **Arbres partagés** : lien public en lecture seule, ou protégé par un mot de passe, avec un aperçu lorsque le lien est collé dans une messagerie.
- **Travail à plusieurs** : propriétaire, éditeur et lecteur, avec invitations par e-mail.
- **Vie privée** : les personnes vivantes n'apparaissent aux visiteurs qu'avec leur nom, leur prénom et leur année de naissance. Chaque utilisateur peut exporter toutes ses données ou supprimer son compte.

## Technologies

Java 21, Spring Boot, Flyway, MySQL pour l'API ; React, TypeScript, Vite, Mantine, React Flow, Motion pour l'interface.

## Licence

Tous droits réservés. Le code est public pour être consulté ; toute copie, modification, redistribution ou réutilisation exige l'accord écrit du titulaire. Voir [`LICENSE`](LICENSE).
