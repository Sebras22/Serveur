# Arbora Serveur

Version auto-hébergée d'Arbora, l'application d'arbres généalogiques : comptes, arbres partageables en lecture seule (lien public ou protégé par mot de passe), membres et invitations. Ce dépôt regroupe le serveur et l'interface.

| Dossier | Contenu |
|---|---|
| [`FamilyTreeBack`](FamilyTreeBack/README.md) | API REST : Java 21, Spring Boot 3, Flyway, MySQL (H2 pour l'installeur) |
| [`FamilyTreeFront`](FamilyTreeFront/README.md) | Interface : React, TypeScript, Vite, Mantine, React Flow, et l'application de bureau Tauri (`src-tauri`) |

Le Local (sans compte, hors ligne) et la Démo (navigateur, sans rien enregistrer) vivent dans des dépôts à part : le code de l'interface y est une copie de `FamilyTreeFront`, sans la partie compte et partage.

## Deux façons de l'utiliser

**Docker (serveur classique).** Le Back démarre avec sa base MySQL, le Front avec nginx.

```bash
cd FamilyTreeBack
cp .env.example .env      # changer JWT_SECRET (32 caractères minimum)
docker compose up --build # API http://localhost:8080/api, Swagger sur /api/swagger-ui.html

cd ../FamilyTreeFront
docker compose up --build # interface http://localhost:3000
```

**Application de bureau Windows (installeur Tauri).** Elle embarque le serveur Java, son propre JRE et `cloudflared` ; les données sont dans `%APPDATA%\app.arbora.server\server`. Depuis `FamilyTreeFront` :

```bash
npm install
npx tauri build --no-bundle   # compile le Front, le Back, le JRE, puis l'exécutable
```

L'exécutable se trouve dans `src-tauri/target/release/arbora-server.exe`. La compilation du Back demande Maven (ou Docker démarré).

Dans les paramètres de l'application, on choisit le partage :

- **Aucun** : le serveur n'écoute que sur cet ordinateur.
- **Tailscale** : adresse créée automatiquement (Tailscale doit être installé).
- **Cloudflare** : domaine personnel avec un jeton de tunnel, stocké dans le coffre du système.

Les inscriptions sont fermées par défaut : seul le premier compte peut être créé, une case permet de les ouvrir.

## Développement

```bash
# Back
cd FamilyTreeBack
mvn test                  # tests unitaires et d'intégration, base H2 en mémoire, sans MySQL

# Front
cd FamilyTreeFront
npm install
npm run dev               # http://localhost:5173, le proxy envoie /api vers le port 8080
npm test                  # Vitest
npm run lint && npm run knip
cd src-tauri && cargo test
```

## Organisation du dépôt

- Un seul dépôt git pour les deux dossiers. Les anciens dépôts séparés sont conservés dans les branches `legacy-back` et `legacy-front`.
- Chaque dossier garde son propre `.gitignore` ; à la racine, seuls les fichiers `README.md` sont suivis parmi les `.md`.
- Pas de commentaires dans le code, une interface ou un type par fichier, pas de code mort (vérifié par ESLint et knip).

## Licence

Tous droits réservés. Le code est public pour être consulté ; toute copie, modification, redistribution ou réutilisation exige l'accord écrit du titulaire. Voir [`LICENSE`](LICENSE).
