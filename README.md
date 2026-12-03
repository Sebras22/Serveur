# Arbora Serveur

Application de généalogie auto-hébergée : on y crée un compte, on construit ses arbres et on les partage avec sa famille. L'installation lance la base de données, l'API et l'interface avec Docker.

## Installation

### 1. Prérequis

- [Git](https://git-scm.com/downloads)
- [Node.js 22](https://nodejs.org)
- [Docker Desktop](https://www.docker.com/products/docker-desktop/), **lancé**
- Sous Windows : [Google Chrome](https://www.google.com/chrome/)

### 2. Installer

```
git clone https://github.com/Sebras22/Serveur.git
cd Serveur
npm run install:server
```

Le premier lancement prend quelques minutes. Le script crée le fichier `.env` avec des mots de passe aléatoires, démarre Arbora et l'ouvre. Sous Windows, il ajoute aussi un raccourci « Arbora Serveur » sur le Bureau.

### 3. Premiers pas

1. Ouvrez <http://127.0.0.1:3200> (ou le raccourci).
2. Cliquez sur « Créer un compte ».
3. Créez un arbre, ou importez un fichier GEDCOM.

À ce stade, Arbora n'est accessible que depuis cet ordinateur.

## Au quotidien

Toutes les commandes se lancent dans le dossier `Serveur`.

| Besoin | Commande |
|---|---|
| Démarrer ou redémarrer | `npm run install:server` (ou le raccourci) |
| Voir les journaux | `npm run logs` |
| Mettre à jour | `git pull` puis `npm run install:server` |
| Désinstaller en gardant les données | `npm run uninstall:server` |
| Désinstaller et **tout supprimer** | `npm run uninstall:server -- --remove-data` |

Pour garder une copie d'un arbre, exportez-le au format GEDCOM depuis l'application. Ce fichier contient les personnes, les liens et les sources, mais pas les comptes, les commentaires, l'historique ni les réglages de partage.

## Partager sur Internet

Aucun nom de domaine n'est nécessaire : [Tailscale Funnel](https://tailscale.com/docs/features/tailscale-funnel) fournit une adresse HTTPS du type `https://<machine>.<réseau>.ts.net`. Vos proches n'ont rien à installer. Votre ordinateur doit rester allumé, avec Docker lancé.

1. Créez d'abord les comptes de la famille.
2. Installez [Tailscale](https://tailscale.com/download) et connectez-vous.
3. Affichez le nom complet de votre machine avec `tailscale status --json` (champ `Self.DNSName`, sans le point final).
4. Dans le fichier `.env`, réglez :

   ```
   APP_PUBLIC_URL=https://<machine>.<réseau>.ts.net
   COOKIE_SECURE=true
   TRUSTED_PROXY=nginx
   REAL_IP_FROM=172.16.0.0/12
   REGISTRATION_OPEN=false
   ```

5. Appliquez les réglages et ouvrez l'accès :

   ```
   npm run install:server
   tailscale funnel --bg 3200
   ```

   La première fois, Tailscale peut demander d'autoriser Funnel : suivez le lien affiché.

6. Dans l'application, ouvrez un arbre, cliquez sur « Partager » et envoyez le lien. Testez-le d'abord sur un téléphone, Wi-Fi coupé.

**Couper l'accès depuis Internet** : `tailscale funnel --https=443 off`. La désinstallation d'Arbora ne le fait pas à votre place.

## Les deux façons de partager

- **Lien en lecture seule** (bouton « Partager ») : public ou protégé par mot de passe, sans compte. Les personnes vivantes n'apparaissent qu'avec leur nom, leur prénom et leur année de naissance.
- **Membres** (dans l’arbre, menu « Plus ») : invitez un proche comme éditeur ou lecteur. Il doit avoir un compte à l'adresse invitée : les inscriptions doivent donc être ouvertes le temps qu'il le crée. Sans serveur d'e-mails configuré, copiez le lien d'invitation affiché et envoyez-le vous-même.

## Réglages (`.env`)

Après toute modification, relancez `npm run install:server`.

| Réglage | Rôle | Valeur de départ |
|---|---|---|
| `PORT` | port d'Arbora sur cet ordinateur | `3200` |
| `BIND_ADDRESS` | qui peut s'y connecter | `127.0.0.1` (cet ordinateur seul) |
| `APP_PUBLIC_URL` | début des liens de partage et d'invitation | `http://localhost:3200` |
| `COOKIE_SECURE` | `true` si l'accès public est en HTTPS | `false` |
| `REGISTRATION_OPEN` | autorise la création de comptes | `true` |
| `TRUSTED_PROXY` | source de l'adresse du visiteur, pour limiter les essais de mot de passe | `nginx` |
| `REAL_IP_FROM` | réseau autorisé à transmettre cette adresse | `127.0.0.1` |
| `GOOGLE_CLIENT_ID` | connexion avec Google (vide : désactivée) | vide |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | envoi des e-mails (`SMTP_HOST` vide : aucun envoi) | vide |

Le fichier `.env` contient les mots de passe de la base : conservez-le tant que vous gardez les données, et ne le publiez jamais.

## En cas de problème

| Problème | Solution |
|---|---|
| « Docker est introuvable ou n'est pas démarré » | Lancez Docker Desktop, attendez qu'il soit prêt, recommencez. |
| « Arbora ne répond pas » | `npm run logs` pour lire l'erreur. |
| Le port 3200 est déjà utilisé | Changez `PORT` dans `.env`, relancez, et adaptez `APP_PUBLIC_URL` (ou la commande Funnel). |
| La base refuse la connexion après suppression de `.env` | Restaurez l'ancien `.env` : les mots de passe ne sont fixés qu'à la création de la base. |

## Développement

| Dossier | Rôle | Tests |
|---|---|---|
| `FamilyTreeBack` | API : Java 21, Spring Boot, Flyway, MySQL | `mvn test` |
| `FamilyTreeFront` | interface : React, TypeScript, Vite, Mantine, React Flow | `npm ci` puis `npm test` |

## Licence

Tous droits réservés. Le code est public pour être consulté ; toute copie, modification, redistribution ou réutilisation exige l'accord écrit du titulaire. Voir [`LICENSE`](LICENSE).
