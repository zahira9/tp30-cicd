# TP 30 — Pipeline CI/CD avec Jenkins, GitHub, Docker et ngrok

**Cours :** Architecture Microservices — Conception, Déploiement et Orchestration

**Objectif :** chaîne d'intégration / livraison continue complète :
`git push` → GitHub → webhook → *ngrok* → **Jenkins** → tests Maven → image Docker → déploiement → *smoke test*.

> Le lab (273) est protégé par connexion ; ce TP s'appuie sur son titre officiel :
> **« TP 30 : Pipeline CI/CD avec Jenkins, GitHub, Docker et ngrok »**.

---

## Captures d'exécution (build #2)

| Vue du build | Rapport de tests (4/4) | Console & smoke test |
|---|---|---|
| ![build](screenshots/tp30-jenkins-build.png) | ![tests](screenshots/tp30-tests.png) | ![console](screenshots/tp30-console.png) |

---

## 1. Architecture mise en place

- **Développeur** : `git push` sur la branche `main`.
- **GitHub** : dépôt `tp30-cicd`, webhook `/github-webhook/`.
- **Internet** : webhook HTTP public fourni par *ngrok*.
- **Hôte Docker** : Jenkins construit l'image, la déploie, puis exécute le smoke test.

| Élément | Rôle | Port |
|---|---|---|
| `tp30-cicd-service` | Microservice Spring Boot 3 / Java 17 testé et livré | 8082 (déployé) |
| Jenkins (conteneur) | Orchestrateur du pipeline | 8081 → 8080 |
| `docker-socket-proxy` | Accès *restreint* au moteur Docker de l'hôte | interne 2375 |
| ngrok | Expose Jenkins publiquement (webhooks GitHub) | interface 4040 |

Un serveur **git smart-HTTP** local (`git-host/`) simule GitHub : c'est exactement le
protocole utilisé par GitHub, donc Jenkins le clone avec `git clone` sans configuration.
Avec un vrai dépôt, il suffit de changer `TP30_REPO_URL` (§6).

---

## 2. Structure du projet

```
tp30-cicd/
├── app/                        # microservice Spring Boot (+ Dockerfile)
├── docker/tools.Dockerfile     # image outil du pipeline (JDK 17 + Maven 3.9)
├── jenkins/                    # image Jenkins + plugins + init.groovy.d
├── git-host/                   # mini "GitHub" (git smart-HTTP)
├── scripts/                    # start / stop / local-ci
├── Jenkinsfile
└── docker-compose.yml
```

---

## 3. Le microservice

| Classe | Rôle |
|---|---|
| `Tp30Application` | point d'entrée Spring Boot |
| `Product` | record validé (`name` non vide, `price` ≥ 0) |
| `ProductService` | stockage en mémoire thread-safe |
| `ProductController` | API REST `GET/POST/PUT/DELETE /api/products` |
| `InfoController` | `GET /api/hello` — expose le numéro de build |

Tests (`ProductControllerTest`, 4 cas) : création et lecture, validation (400),
mise à jour et suppression, exposition du build. Couverture mesurée avec **JaCoCo**.

---

## 4. Le pipeline

Cinq étapes : `Checkout` → `Tests & couverture` → `Docker build` → `Deploiement` → `Smoke test`,
plus les actions `post` (suppression du conteneur, verdict).

### Résultat d'exécution (build #2)

```
BUILD #2 -> SUCCESS (5 min 29 s)
  Checkout             SUCCESS    1,1 s
  Tests & couverture   SUCCESS  161,8 s
  Docker build         SUCCESS  131,8 s
  Deploiement          SUCCESS    2,4 s
  Smoke test           SUCCESS   16,2 s

Test report Jenkins : 4/4 PASSED (failCount: 0)
Smoke test          : {"id":1,"name":"Produit CI/CD","price":42.0}
```

---

## 5. Mise en route

```powershell
cd tp30-cicd
copy .env.example .env      # renseigner NGROK_AUTHTOKEN
.\scripts\start.ps1         # démarre proxy + Jenkins (+ ngrok)
```

- Jenkins : <http://localhost:8081> — **admin / admin**
- Job : `tp30` → `tp30-pipeline` → *Build Now*
- Rejouer la chaîne hors Jenkins : `.\scripts\local-ci.ps1`
- Tout arrêter : `.\scripts\stop.ps1` (ou `-Purge`)

---

## 6. Brancher un vrai dépôt GitHub

1. Pousser le projet sur `https://github.com/<compte>/tp30-cicd.git` (branche `main`).
2. Renseigner `.env` : `TP30_REPO_URL`, `TP30_REPO_BRANCH=main`, `NGROK_AUTHTOKEN`.
3. Redémarrer : `.\scripts\start.ps1 -Rebuild`.
4. GitHub → *Settings → Webhooks* : URL `https://<sous-domaine>.ngrok-free.app/github-webhook/`,
   type `application/json`, événement *Just the push event*.

---

## 7. Difficultés rencontrées et solutions

| Problème observé | Cause | Solution retenue |
|---|---|---|
| `docker inspect` → 403 | proxy Docker trop restrictif (`/info`, `/plugins`) | activer `INFO`, `PLUGINS`, `VERSION`, `EVENTS` |
| `Docker.build(String)` introuvable | l'API est `docker.build(image, args)`, `args` finit par le contexte | `docker.build(tag, "-f app/Dockerfile ... app")` |
| `RejectedAccessException` | sandbox Groovy sur les closures `docker{}` | approbation de la signature générique |
| image inexistante pour le stage de tests | œuf-poule au 1er build | image outil construite en amont |
| health check KO | Jenkins n'est pas sur le réseau hôte | â–¹ curl en `--network host` |
| POST → 400 | quoting du shell et accents | payload dans une image jetable |
| `no such file: /entrypoint.sh` | CRLF sur un script shell | `.gitattributes` `eol=lf` |

---

## 8. Limites et pistes d'amélioration

- publier l'image dans un registre (`docker.withRegistry(...) { push() }`) ;
- ngrok change d'URL à chaque redémarrage (offre gratuite) ;
- production : conserver la sandbox, signer les artefacts, déployer sur Kubernetes (TP 33).