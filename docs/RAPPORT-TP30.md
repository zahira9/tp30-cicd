# TP 30 — Pipeline CI/CD avec Jenkins, GitHub, Docker et ngrok

**Cours :** Architecture Microservices — Conception, Déploiement et Orchestration
**Auteur :** Étudiant TP30
**Objectif :** mettre en place une chaîne d'intégration / livraison continue complète :
`git push` → GitHub → webhook → *ngrok* → **Jenkins** → tests Maven → image Docker → déploiement → *smoke test*.

---

## 1. Architecture mise en place

```
 Développeur                GitHub                 Internet                Hôte Docker
┌──────────────┐      ┌───────────────┐      ┌──────────────┐      ┌─────────────────────────┐
│ git push     │─────▶│ dépôt tp30-   │─────▶│ webhook HTTP │─────▶│ ngrok ──▶ Jenkins :8080  │
│ (branche     │      │ cicd          │      │ /github-     │      │   │                      │
│  tp30/lab)   │      │               │      │  webhook/    │      │   ├─ mvn verify (tests)  │
└──────────────┘      └───────────────┘      └──────────────┘      │   ├─ docker build        │
                                                                  │   ├─ docker run  :8082   │
                                                                  │   └─ smoke test          │
                                                                  └─────────────────────────┘
```

| Élément | Rôle | Port |
|---|---|---|
| `tp30-cicd-service` | Microservice Spring Boot 3 / Java 17 testé et livré | 8082 (déployé) |
| Jenkins (conteneur) | Orchestrateur du pipeline | 8081 → 8080 |
| `docker-socket-proxy` | Accès *restreint* au moteur Docker de l'hôte | interne 2375 |
| ngrok | Expose Jenkins publiquement (webhooks GitHub) | interface 4040 |
| Dépôt git | `main` + `tp30/lab` | — |

> Dans ce TP, un serveur **git smart-HTTP** local (`git-host/`) simule GitHub : c'est
> exactement le protocole utilisé par GitHub, donc Jenkins le clone avec `git clone`
> sans aucune configuration particulière. Avec un vrai dépôt, il suffit de changer
> `TP30_REPO_URL` (voir §6).

---

## 2. Structure du projet

```
tp30-cicd/
├── app/                        # microservice Spring Boot
│   ├── pom.xml
│   ├── Dockerfile              # build multi-étapes (Maven -> image finale JDK 17)
│   └── src/{main,test}/java/... # contrôleurs REST + tests JUnit 5
├── docker/
│   └── tools.Dockerfile        # image "outil" du pipeline (JDK 17 + Maven 3.9)
├── jenkins/
│   ├── Dockerfile              # Jenkins LTS + Maven + Docker CLI + ngrok + plugins
│   ├── plugins.txt             # plugins installés au build (reproductible)
│   └── init.groovy.d/          # configuration "as code" au démarrage
├── git-host/                   # mini "GitHub" (git smart-HTTP)
├── scripts/{start,stop,local-ci}.ps1
├── Jenkinsfile                 # pipeline déclaratif
└── docker-compose.yml
```

---

## 3. Le microservice

Classes principales :

| Classe | Rôle |
|---|---|
| `Tp30Application` | point d'entrée Spring Boot |
| `Product` | enregistrement (record) validé (`name` non vide, `price` ≥ 0) |
| `ProductService` | stockage en mémoire thread-safe |
| `ProductController` | API REST `GET/POST/PUT/DELETE /api/products` |
| `InfoController` | `GET /api/hello` — expose le numéro de build |

Endpoints d'exploitation (Actuator) : `/actuator/health`, `/actuator/info`, `/actuator/metrics`.

**Tests (`ProductControllerTest`, 4 cas)** : création + lecture, validation (400),
mise à jour + suppression, exposition du build. Couverture mesurée avec **JaCoCo**.

---

## 4. Le pipeline (`Jenkinsfile`)

```groovy
pipeline {
  agent any
  options  { timestamps(); disableConcurrentBuilds(); buildDiscarder(logRotator(numToKeepStr:'10')); timeout(time:25, unit:'MINUTES') }
  triggers { githubPush() }                 // webhook GitHub -> ngrok -> Jenkins
  environment { IMAGE_NAME='tp30-cicd-service'; APP_PORT='8082'; APP_IMAGE="${IMAGE_NAME}:${env.BUILD_NUMBER}" }
  stages {
    stage('Checkout')           { /* affiche le commit construit */ }
    stage('Tests & couverture') { /* image outil + mvn clean verify + archive JUnit */ }
    stage('Docker build')       { /* docker.build(APP_IMAGE, "-f app/Dockerfile ... app") */ }
    stage('Deploiement')        { /* docker run -p 8082:8080 */ }
    stage('Smoke test')         { /* health, /api/hello, POST + GET /api/products */ }
  }
  post { success {...}; always { /* suppression du conteneur */ }; failure {...} }
}
```

### Résultat d'exécution (build #6)

```
BUILD #6 -> SUCCESS (139 s)
  Checkout             SUCCESS    0,5 s
  Tests & couverture   SUCCESS   66 s
  Docker build         SUCCESS   47 s
  Deploiement          SUCCESS    2 s
  Smoke test           SUCCESS   18 s

Test report Jenkins : 4/4 PASSED (failCount: 0, duration 10,2 s)
Smoke test          : {"id":1,"name":"Produit CI/CD","price":42.0}
```

---

## 5. Mise en route

```powershell
cd tp30-cicd
copy .env.example .env      # renseigner NGROK_AUTHTOKEN
.\scripts\start.ps1         # démarre proxy + Jenkins (+ ngrok) et affiche l'URL publique
```

* Jenkins : <http://localhost:8081> — **admin / admin**
* Job : `tp30` → `tp30-pipeline` → *Build Now*
* Pour rejouer la chaîne hors Jenkins : `.\scripts\local-ci.ps1`
* Pour tout arrêter : `.\scripts\stop.ps1` (ou `-Purge`)

---

## 6. Brancher un vrai dépôt GitHub

1. Créer le dépôt `tp30-cicd` sur GitHub et y pousser le projet :
   ```bash
   git remote add origin https://github.com/<compte>/tp30-cicd.git
   git push -u origin main tp30/lab
   ```
2. Renseigner dans `.env` :
   ```ini
   TP30_REPO_URL=https://github.com/<compte>/tp30-cicd.git
   TP30_REPO_BRANCH=tp30/lab
   NGROK_AUTHTOKEN=<token ngrok>
   ```
3. Redémarrer : `.\scripts\start.ps1 -Rebuild` puis relancer Jenkins.
4. GitHub → *Settings → Webhooks → Add webhook* :
   * **Payload URL** : `https://<sous-domaine>.ngrok-free.app/github-webhook/`
     (URL affichée par `start.ps1` / `docker compose logs ngrok`)
   * **Content type** : `application/json`
   * **Événement** : *Just the push event*

Les dépôts privés nécessitent un identifiant GitHub dans Jenkins
(*Manage Jenkins → Credentials*, puis `TP30_REPO_CREDENTIALS`).

---

## 7. Difficultés rencontrées et solutions (retour d'expérience)

| Problème observé | Cause | Solution retenue |
|---|---|---|
| `docker inspect` → **403 Forbidden** dans le pipeline | Le proxy Docker n'autorisait que quelques endpoints ; `docker-workflow` interroge aussi `/plugins` et `/info` | Activer `INFO`, `PLUGINS`, `VERSION`, `EVENTS` sur `docker-socket-proxy` |
| `MissingMethodException: Docker.build(String)` | Mauvais usage de l'API : la signature est **`docker.build(image, args)`**, et `args` doit **finir par le contexte** | `docker.build(tag, "-f app/Dockerfile --build-arg ... app")` |
| `RejectedAccessException: GroovyObject invokeMethod` | Sandbox Groovy de Jenkins sur les closures `docker{}` ; la signature détaillée contient `$` et n'est pas validable par le whitelist statique | Approbation de la signature **générique** `GroovyObject invokeMethod` via `init.groovy.d` |
| `inside()` sur une image inexistante au 1er build (œuf-poule) | Le stage de tests réutilisait l'image applicative pas encore construite | Construire d'abord une image **outil** (`docker/tools.Dockerfile`) |
| Health check KO alors que Spring Boot démarre | Le conteneur Jenkins n'est pas sur le réseau hôte : `localhost:8082` n'est pas joignable depuis son namespace | Smoke test via un conteneur `curl` en `--network host` |
| POST → 400 avec `-d '{"name":"..."}'` | Quoting du shell (Jenkins) + accents | Payload dans une **image jetable** (fichier JSON embarqué) |
| `exec /entrypoint.sh: no such file` | Fins de ligne **CRLF** (Windows) sur un script shell | `.gitattributes` : `text eol=lf` pour `*.sh`, `Jenkinsfile`, `Dockerfile` |
| Conteneur Jenkins sans réseau / ports | Recréation partielle due à un port déjà occupé | Ordre de démarrage explicite (`proxy` puis `jenkins`) |

---

## 8. Limites et pistes d'amélioration

* L'image `tp30-cicd-service` est **localement** construite puis déployée : pour un
  vrai registre, ajouter `docker.withRegistry('https://registry.hub.docker.com', 'dockerhub-cred') { image.push() }`.
* Le site ngrok change d'URL à chaque redémarrage (offre gratuite) : il faut
  mettre à jour le webhook GitHub.
* Production : conserver la sandbox, signer les artefacts, utiliser un `Deployment`
  Kubernetes (cf. TP 31/33) et un vrai registre.
