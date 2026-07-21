# KYC Backend — Spring Boot

Backend Spring Boot qui relie le frontend React (`kyc-vc-project-kyc-front-react`)
aux services d'identité vérifiable **walt.id** (`kyc-offline-prodigy`). Il
remplace le prototype Flask/Python (`app.py`) mentionné dans les commentaires
du front, en suivant **exactement** le contrat REST déjà documenté dans
`frontend/kyc-react/src/api/*.js`.

```
┌─────────────────┐        REST /api/*        ┌──────────────────────┐        REST        ┌─────────────────────┐
│  React (Vite)    │ ───────────────────────▶ │   Spring Boot         │ ─────────────────▶ │  walt.id (Docker)    │
│  localhost:5173  │ ◀─────────────────────── │   localhost:8080      │ ◀───────────────── │  wallet/issuer/verif.│
└─────────────────┘        JSON               └──────────────────────┘      JSON/JWT       └─────────────────────┘
                                                        │
                                                        ▼
                                               data/registre.json
                                               data/issuer-public-keys.json
                                          (persistance locale, fichiers JSON)
```

Le frontend ne parle **jamais** directement à walt.id : `src/api/client.js`
centralise tous les appels vers `http://localhost:8080/api`, et c'est
Spring Boot qui joue le rôle de pont, exactement comme prévu dans les
commentaires déjà présents dans le code React.

---

## 1. Ce qui a été fait

Un projet Maven Spring Boot complet a été généré dans `kyc-backend-springboot/`,
avec l'arborescence suivante :

```
kyc-backend-springboot/
├── pom.xml
├── src/main/resources/application.yml
└── src/main/java/mg/kyc/backend/
    ├── KycBackendApplication.java     # point d'entrée
    ├── config/                        # propriétés + CORS
    │   ├── CorsConfig.java
    │   ├── WaltIdProperties.java
    │   └── StorageProperties.java
    ├── controller/                    # 6 contrôleurs REST = 6 fichiers api/*.js du front
    │   ├── DashboardController.java
    │   ├── EnrolementController.java
    │   ├── RegistreController.java
    │   ├── CitoyenController.java
    │   ├── RevocationController.java
    │   └── VerificationController.java
    ├── dto/                           # objets d'échange (contrat REST)
    ├── service/                       # logique métier
    │   ├── WaltIdClient.java          # portage de kyc_pipeline.py
    │   ├── VerificationService.java   # portage de verifier_offline_final.py
    │   ├── EnrolementService.java     # portage de la route enrolement() de app.py
    │   ├── RegistreService.java
    │   ├── RevocationService.java
    │   └── DashboardService.java
    ├── repository/                    # persistance fichier JSON (data/)
    │   ├── CitoyenRepository.java
    │   └── IssuerKeyStore.java
    ├── model/Citoyen.java
    └── exception/                     # gestion d'erreurs -> réponses HTTP normalisées
```

---

## 2. Comment chaque endpoint a été déduit

Le frontend documentait déjà, en commentaire au-dessus de chaque fonction
d'appel API, la route Spring Boot attendue. J'ai simplement implémenté ces
contrats à la lettre :

| Fichier front              | Méthode JS              | Endpoint Spring Boot                     | Contrôleur                  |
|-----------------------------|--------------------------|-------------------------------------------|------------------------------|
| `api/dashboard.js`          | `getDashboard()`         | `GET /api/dashboard`                      | `DashboardController`        |
| `api/enrolement.js`         | `creerEnrolement()`      | `POST /api/enrolements`                   | `EnrolementController`       |
| `api/enrolement.js`         | `telechargerCarte()`     | `GET /api/enrolements/{niu}/carte`        | `EnrolementController`       |
| `api/registre.js`           | `getRegistre()`          | `GET /api/registre?q=...`                 | `RegistreController`         |
| `api/revocation.js`         | `rechercherCitoyen()`    | `GET /api/citoyens/recherche?q=...`       | `CitoyenController`          |
| `api/revocation.js`         | `revoquerCitoyen()`      | `POST /api/revocations`                   | `RevocationController`       |
| `api/verification.js`       | `verifierCredential()`   | `POST /api/verifications` (multipart)     | `VerificationController`     |

Chaque DTO (`EnrolementRequest`, `RegistreEntry`, `VerificationResponse`...)
reproduit champ pour champ les structures JSON décrites dans les commentaires
JSDoc du front, pour qu'aucune adaptation ne soit nécessaire côté React.

---

## 3. Comment la logique métier walt.id a été portée

Le dossier `kyc-offline-prodigy-main/` contient des scripts Python qui
pilotent les 3 services walt.id (`wallet-api`, `issuer-api`, `verifier-api`)
via `curl`. Ces scripts m'ont servi de spécification pour écrire l'équivalent
Java :

### `WaltIdClient` ← portage de `kyc_pipeline.py`
- `ensureLogin()` : crée le compte démo si besoin, se connecte à
  `wallet-api` (`POST /wallet-api/auth/login`), récupère le cookie de
  session, le `wallet_id` puis le `did` — équivalent de `ensure_login()`.
- `ensureIssuer()` : onboarde un émetteur une seule fois sur `issuer-api`
  (`POST /onboard/issuer`) et **met en cache sa clé publique** dans
  `data/issuer-public-keys.json` — équivalent de `ensure_issuer()`, sauf que
  l'état est gardé en mémoire + fichier plutôt que dans `state/issuer.json`.
- `emettreCredential()` : construit la requête d'émission (`credentialData`,
  `mapping`), l'envoie à `issuer-api` (`POST /openid4vc/jwt/issue`), récupère
  l'« offer » `openid-credential-offer://...`, puis le fait recevoir dans le
  wallet (`POST /wallet-api/wallet/{id}/exchange/useOfferRequest`) —
  équivalent de `issue_credential()`.

### `VerificationService` ← portage de `verifier_offline_final.py`
Le script Python vérifie un JWT **sans aucun appel réseau** : il retrouve la
clé publique ES256 de l'émetteur (mise en cache localement), vérifie la
signature avec `openssl`, contrôle l'expiration et la révocation. Le
`VerificationService` fait exactement la même chose avec la bibliothèque
**Nimbus JOSE+JWT** (`ECDSAVerifier`) à la place d'un appel `openssl` en
sous-processus — plus robuste et sans dépendance externe :

1. `SignedJWT.parse(...)` — parsing du JWT (header/payload/signature)
2. Récupération de la clé publique via `issuer` (`iss`) dans
   `data/issuer-public-keys.json`
3. `jwt.verify(new ECDSAVerifier(publicKey))` — vérification cryptographique
4. Vérification de `exp`
5. Vérification de la révocation (recherche dans `data/registre.json`)
6. Retour du `credentialSubject` (nom, prénom, date de naissance, ville, CIN, NIU)

Ainsi, la promesse du projet Python — **« Identité Vérifiable Sans Connexion
Internet »** — est conservée : une fois la clé de l'émetteur en cache, la
route `POST /api/verifications` ne fait plus aucun appel réseau à walt.id.

### `EnrolementService` ← portage de la route `enrolement()` de `app.py`
- valide les champs obligatoires (`prenom`, `nom`, `nin`, `dateNaissance`,
  `biometrieConfirmee`) → sinon `400` avec `{ message, erreurs }`
- génère un NIU unique (`MG` + année + 6 chiffres aléatoires, avec contrôle
  d'unicité contre le registre)
- simule les empreintes de la capture biométrique (hash SHA-256 — **aucune
  donnée biométrique brute n'est stockée**, comme dans le prototype d'origine)
- appelle `WaltIdClient.emettreCredential(...)`
- persiste le citoyen dans `data/registre.json`, avec le JWT du credential
  embarqué, pour permettre le téléchargement de la « carte » et sa
  vérification offline ultérieure

---

## 4. Persistance

Pas de base de données dans ce POC : les données sont stockées dans des
fichiers JSON sous `kyc-backend-springboot/data/` (créé automatiquement au
démarrage), exactement dans l'esprit des dossiers `data/` et `state/` du
projet Python :

| Fichier                              | Contenu                                             |
|---------------------------------------|------------------------------------------------------|
| `data/registre.json`                  | Liste des citoyens enrôlés (registre national)       |
| `data/issuer-public-keys.json`        | Cache des clés publiques d'émetteurs (vérif. offline)|

`CitoyenRepository` protège les écritures avec un verrou (`ReentrantLock`)
pour éviter toute corruption en cas d'accès concurrents. **Pour une mise en
production réelle**, remplacer ce repository par Spring Data JPA +
PostgreSQL (voir section 8).

---

## 5. Lancer l'ensemble (front + back + walt.id)

### Étape 1 — Démarrer walt.id (Docker)
```bash
cd kyc-offline-prodigy-main
./setup.sh          # démarre wallet-api / issuer-api / verifier-api + onboarding initial
```
Cela expose : `wallet-api` sur `:7001`, `verifier-api` sur `:7003`,
`issuer-api` sur `:7004` (valeurs déjà dans `application.yml`).

> Si vous n'avez pas encore Docker/walt.id configuré, mettez
> `kyc.waltid.enabled: false` dans `application.yml` : l'enrôlement
> fonctionnera alors en **mode dégradé** (credential simulé, sans JWT signé),
> ce qui suffit pour tester le reste du flux front ↔ back.

### Étape 2 — Démarrer le backend Spring Boot
```bash
cd kyc-backend-springboot
mvn spring-boot:run
```
Le backend écoute sur `http://localhost:8080`, API sous `/api/...`.

### Étape 3 — Démarrer le frontend React
```bash
cd kyc-vc-project-kyc-front-react/frontend/kyc-react
npm install
npm run dev
```
Le frontend est déjà configuré (`.env` → `VITE_API_BASE_URL=http://localhost:8080/api`)
pour appeler le backend Spring Boot. Ouvrez `http://localhost:5173`.

---

## 6. CORS

Le navigateur bloque par défaut les requêtes cross-origin entre `:5173`
(front) et `:8080` (back). `CorsConfig` autorise explicitement l'origine
`http://localhost:5173` pour tout `/api/**` (configurable via
`cors.allowed-origins` dans `application.yml`).

Alternative sans CORS : décommenter le bloc `proxy` déjà présent (mais
commenté) dans `vite.config.js`, et utiliser `baseURL: "/api"` dans
`client.js` — Vite proxifiera alors les requêtes vers `:8080` côté serveur.

---

## 7. Gestion des erreurs

`GlobalExceptionHandler` centralise la traduction des exceptions métier vers
le format `{ message, erreurs }` déjà attendu par le front (`err?.response?.data?.message`,
`err?.response?.data?.erreurs` dans `Enrolement.jsx`) :

| Exception                        | HTTP | Cas d'usage                                      |
|-----------------------------------|------|---------------------------------------------------|
| `MethodArgumentNotValidException` | 400  | champs `@NotBlank` manquants                       |
| `ValidationMetierException`       | 400  | biométrie non confirmée, etc.                      |
| `RessourceIntrouvableException`   | 404  | NIU/NIN inconnu, credential absent                 |
| `WaltIdIndisponibleException`     | 502  | `wallet-api`/`issuer-api`/`verifier-api` injoignable|

---

## 8. Aller plus loin (hors périmètre de ce POC)

- **Sécurité** : ajouter Spring Security + JWT pour authentifier les agents
  de guichet (le champ `agentId` est actuellement codé en dur dans
  `EnrolementController`).
- **Base de données réelle** : remplacer `CitoyenRepository` (fichier JSON)
  par Spring Data JPA + PostgreSQL ; le reste du code (services, contrôleurs)
  n'a pas besoin de changer grâce à l'interface du repository.
- **Liste de révocation walt.id** : `RevocationService` marque aujourd'hui le
  citoyen comme `REVOQUE` uniquement dans le registre local. Pour une
  révocation cryptographique complète, appeler aussi l'API de révocation de
  `verifier-api`/`issuer-api` (équivalent de `state/revocation_list.json`
  dans `revoke_agent.py`), afin que la vérification hors-ligne détecte la
  révocation même sur un poste n'ayant pas resynchronisé le registre.
- **Tests** : ajouter des tests d'intégration (`@SpringBootTest` +
  `MockMvc`) sur chaque contrôleur, et un test unitaire sur
  `VerificationService` avec un JWT de test signé en ES256.
- **Docker Compose global** : un `docker-compose.yml` à la racine du monorepo
  pourrait démarrer walt.id + Spring Boot + un build statique du front en une
  seule commande.

---

## 9. Résumé du dialogue entre les 3 briques

```
1. Agent ouvre /enrolement et remplit le formulaire
   → React POST /api/enrolements
   → Spring Boot valide, génère le NIU, appelle walt.id (login + onboarding + émission)
   → walt.id renvoie un JWT signé (credential vérifiable)
   → Spring Boot stocke le citoyen + JWT dans data/registre.json
   → React affiche le résultat et propose le téléchargement de la carte

2. Un vérificateur ouvre /verification et dépose le fichier carte_XXX.json
   → React POST /api/verifications (multipart)
   → Spring Boot extrait le JWT, vérifie la signature avec la clé publique
     mise en cache (aucun appel réseau à walt.id), vérifie expiration + révocation
   → réponse { valide: true, sujet: {...} } affichée instantanément

3. Un agent révoque une identité sur /revocation
   → React GET /api/citoyens/recherche puis POST /api/revocations
   → Spring Boot marque le citoyen REVOQUE dans le registre
   → toute vérification offline ultérieure de ce credential échouera désormais
```
