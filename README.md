# Arbora Serveur

Arbora est une application de généalogie moderne pour créer, visualiser et partager un arbre familial. La version serveur est auto-hébergée : on y crée un compte, puis on construit ses arbres et on les partage avec sa famille.

Elle existe sous deux formes : un serveur classique, avec son API et son interface web, ou une application de bureau Windows qui embarque tout le nécessaire et peut publier l'arbre sur une adresse personnelle.

| Dossier | Rôle |
|---|---|
| [`FamilyTreeBack`](FamilyTreeBack/README.md) | L'API et la base de données |
| [`FamilyTreeFront`](FamilyTreeFront/README.md) | L'interface web et l'application de bureau |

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

Java 21, Spring Boot, Flyway, MySQL pour l'API ; React, TypeScript, Vite, Mantine, React Flow, Motion pour l'interface ; Tauri 2 pour l'application de bureau.

## Licence

Tous droits réservés. Le code est public pour être consulté ; toute copie, modification, redistribution ou réutilisation exige l'accord écrit du titulaire. Voir [`LICENSE`](LICENSE).
