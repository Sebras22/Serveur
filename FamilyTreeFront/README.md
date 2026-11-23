# FamilyTreeFront

Interface de l'application d'arbres généalogiques (React, TypeScript, Vite, React Flow).

## Lancer avec Docker

Le backend (FamilyTreeBack) doit tourner sur le port 8080.

```bash
docker compose up --build
```

Application : http://localhost:3000 (nginx sert le front et relaie `/api` vers le backend, voir `BACKEND_URL` dans `.env.example`).

## Développement local

```bash
npm install
npm run dev
```

Application : http://localhost:5173 (le proxy Vite redirige `/api` vers http://localhost:8080).

## Architecture

Le code est organisé **par fonctionnalité**. L'alias `@/` pointe sur `src/`.

```
src/
├── main.tsx              Point d'entrée (styles, providers, <App />)
├── app/                  Assemblage de l'application
│   ├── App.tsx           Routes
│   └── providers/        AppProviders (i18n, thème, Mantine, router, auth, dialogues)
├── interfaces/           Toutes les interfaces et tous les types, un par fichier
│   └── api/ components/ domain/ state/ i18n/ theme/ ui/ window/
├── features/             Une fonctionnalité = un dossier autonome
│   ├── auth/             Connexion / inscription, bouton Google
│   ├── account/          Compte utilisateur, page de confidentialité
│   ├── errors/           Page 404
│   ├── trees/            Liste des arbres, espace de travail, canvas, vue d'ensemble
│   ├── persons/          Fiche, formulaire, panneau, couples
│   ├── sharing/          Partage, membres, invitations, vue publique
│   ├── tools/            Doublons, corbeille, import, liste de personnes
│   └── onboarding/       Assistant de démarrage
│       └── (chaque feature) components/  hooks/  pages/
├── domain/               Logique métier pure, sans React ni UI
│   └── dates, graph, kinship, consistency, layout, visibility, stats, places
├── shared/               Briques transverses réutilisables
│   ├── api/              Client HTTP et types de l'API
│   ├── auth/             Contexte d'authentification (session)
│   ├── i18n/             Traductions fr / en
│   ├── theme/            Thème clair / sombre, couleur de marque, thème Mantine
│   ├── layout/           En-tête de page
│   └── ui/               Modal, dialogues, menu, icônes, illustrations, ErrorPage
└── styles/               CSS global découpé par zone (importé dans l'ordre par index.css)
```

### Règles de dépendance (vérifiées par ESLint, `boundaries/dependencies`)

| Couche | Peut importer |
|---|---|
| `domain` | `domain`, `shared` |
| `shared` | `shared`, `domain` |
| `features` | `shared`, `domain`, autres `features` |
| `app` | tout |

`shared` et `domain` ne connaissent jamais les fonctionnalités. Pour ajouter un écran : créer `features/<nom>/pages/`, puis déclarer la route dans `app/App.tsx`.

### Pages d'erreur

- **404** : toute route inconnue (`features/errors`).
- **403 / 404 / 500 / serveur injoignable** : composant `shared/ui/ErrorPage`, utilisé quand un arbre, un lien de partage ou une invitation ne peut pas être chargé (le statut vient de `errorStatus(e)`).
- **Plantage d'affichage** : `RouteErrorBoundary` affiche la page 500 au lieu d'un écran blanc, et se réinitialise à la navigation.

### Interface

L'interface utilise **Mantine 8** (React 18). Les jetons de couleur de l'application (`--primary`, `--surface`…) restent la source de vérité : `shared/theme/mantineTheme.ts` et `styles/mantine-bridge.css` les relient à Mantine.

### Qualité

```bash
npm test          # tests unitaires (Vitest) : domaine, statistiques, lieux, traductions
npm run lint      # ESLint (React, hooks, accessibilité, architecture)
npm run knip      # code, exports et dépendances inutilisés
npm run analyze   # taille du bundle
npm run build     # tsc + vite build
```

## Sécurité

`nginx/security-headers.conf` pose une politique `Content-Security-Policy` stricte sur l'interface (scripts, styles et frames limités au site et à Google Identity Services pour le bouton de connexion), ainsi que `X-Frame-Options`, `Permissions-Policy` et `Referrer-Policy`. Les routes `/api/` et `/s/` (pages d'aperçu du partage, générées par le backend) ne reçoivent que les en-têtes de base.

## Points d'attention

- Vue en arbre descendant : placement vertical selon l'année de naissance, échelle à gauche (trait tous les 25 ans, année affichée tous les 50 ans).
- Les incohérences (parent plus jeune que l'enfant, décès avant naissance…) sont signalées en rouge, jamais bloquées.
- Français / anglais, thème clair / sombre, mobile.
- Carte de France des lieux de naissance dans la vue d'ensemble (fond de carte des départements embarqué, aucune requête externe).
- Connexion Google : le bouton apparaît quand `GOOGLE_CLIENT_ID` est configuré côté backend.
