# TP 30 â€” Pipeline CI/CD avec Jenkins, GitHub, Docker et ngrok

**Cours :** Architecture Microservices â€” Conception, DÃ©ploiement et Orchestration
**Auteur :** Ã‰tudiant TP30
**Objectif :** mettre en place une chaÃ®ne d'intÃ©gration / livraison continue complÃ¨te :
`git push` â†’ GitHub â†’ webhook â†’ *ngrok* â†’ **Jenkins** â†’ tests Maven â†’ image Docker â†’ dÃ©ploiement â†’ *smoke test*.

---

## 1. Architecture mise en place

```
 DÃ©veloppeur                GitHub                 Internet                HÃ´te Docker
â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”      â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”      â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”      â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”
â”‚ git push     â”‚â”€â”€â”€â”€â”€â–¶â”‚ dÃ©pÃ´t tp30-   â”‚â”€â”€â”€â”€â”€â–¶â”‚ webhook HTTP â”‚â”€â”€â”€â”€â”€â–¶â”‚ ngrok â”€â”€â–¶ Jenkins :8080  â”‚
â”‚ (branche     â”‚      â”‚ cicd          â”‚      â”‚ /github-     â”‚      â”‚   â”‚                      â”‚
â”‚  tp30/lab)   â”‚      â”‚               â”‚      â”‚  webhook/    â”‚      â”‚   â”œâ”€ mvn verify (tests)  â”‚
â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜      â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜      â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜      â”‚   â”œâ”€ docker build        â”‚
                                                                  â”‚   â”œâ”€ docker run  :8082   â”‚
                                                                  â”‚   â””â”€ smoke test          â”‚
                                                                  â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜
```

| Ã‰lÃ©ment | RÃ´le | Port |
|---|---|---|
| `tp30-cicd-service` | Microservice Spring Boot 3 / Java 17 testÃ© et livrÃ© | 8082 (dÃ©ployÃ©) |
| Jenkins (conteneur) | Orchestrateur du pipeline | 8081 â†’ 8080 |
| `docker-socket-proxy` | AccÃ¨s *restreint* au moteur Docker de l'hÃ´te | interne 2375 |
| ngrok | Expose Jenkins publiquement (webhooks GitHub) | interface 4040 |
| DÃ©pÃ´t git | `main` + `tp30/lab` | â€” |

> Dans ce TP, un serveur **git smart-HTTP** local (`git-host/`) simule GitHub : c'est
> exactement le protocole utilisÃ© par GitHub, donc Jenkins le clone avec `git clone`
> sans aucune configuration particuliÃ¨re. Avec un vrai dÃ©pÃ´t, il suffit de changer
> `TP30_REPO_URL` (voir Â§6).

---

## 2. Structure du projet

```
tp30-cicd/
â”œâ”€â”€ app/                        # microservice Spring Boot
â”‚   â”œâ”€â”€ pom.xml
â”‚   â”œâ”€â”€ Dockerfile              # build multi-Ã©tapes (Maven -> image finale JDK 17)
â”‚   â””â”€â”€ src/{main,test}/java/... # contrÃ´leurs REST + tests JUnit 5
â”œâ”€â”€ docker/
â”‚   â””â”€â”€ tools.Dockerfile        # image "outil" du pipeline (JDK 17 + Maven 3.9)
â”œâ”€â”€ jenkins/
â”‚   â”œâ”€â”€ Dockerfile              # Jenkins LTS + Maven + Docker CLI + ngrok + plugins
â”‚   â”œâ”€â”€ plugins.txt             # plugins installÃ©s au build (reproductible)
â”‚   â””â”€â”€ init.groovy.d/          # configuration "as code" au dÃ©marrage
â”œâ”€â”€ git-host/                   # mini "GitHub" (git smart-HTTP)
â”œâ”€â”€ scripts/{start,stop,local-ci}.ps1
â”œâ”€â”€ Jenkinsfile                 # pipeline dÃ©claratif
â””â”€â”€ docker-compose.yml
```

---

## 3. Le microservice

Classes principales :

| Classe | RÃ´le |
|---|---|
| `Tp30Application` | point d'entrÃ©e Spring Boot |
| `Product` | enregistrement (record) validÃ© (`name` non vide, `price` â‰¥ 0) |
| `ProductService` | stockage en mÃ©moire thread-safe |
| `ProductController` | API REST `GET/POST/PUT/DELETE /api/products` |
| `InfoController` | `GET /api/hello` â€” expose le numÃ©ro de build |

Endpoints d'exploitation (Actuator) : `/actuator/health`, `/actuator/info`, `/actuator/metrics`.

**Tests (`ProductControllerTest`, 4 cas)** : crÃ©ation + lecture, validation (400),
mise Ã  jour + suppression, exposition du build. Couverture mesurÃ©e avec **JaCoCo**.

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

### RÃ©sultat d'exÃ©cution (build #6)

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
.\scripts\start.ps1         # dÃ©marre proxy + Jenkins (+ ngrok) et affiche l'URL publique
```

* Jenkins : <http://localhost:8081> â€” **admin / admin**
* Job : `tp30` â†’ `tp30-pipeline` â†’ *Build Now*
* Pour rejouer la chaÃ®ne hors Jenkins : `.\scripts\local-ci.ps1`
* Pour tout arrÃªter : `.\scripts\stop.ps1` (ou `-Purge`)

---

## 6. Brancher un vrai dÃ©pÃ´t GitHub

1. CrÃ©er le dÃ©pÃ´t `tp30-cicd` sur GitHub et y pousser le projet :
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
3. RedÃ©marrer : `.\scripts\start.ps1 -Rebuild` puis relancer Jenkins.
4. GitHub â†’ *Settings â†’ Webhooks â†’ Add webhook* :
   * **Payload URL** : `https://<sous-domaine>.ngrok-free.app/github-webhook/`
     (URL affichÃ©e par `start.ps1` / `docker compose logs ngrok`)
   * **Content type** : `application/json`
   * **Ã‰vÃ©nement** : *Just the push event*

Les dÃ©pÃ´ts privÃ©s nÃ©cessitent un identifiant GitHub dans Jenkins
(*Manage Jenkins â†’ Credentials*, puis `TP30_REPO_CREDENTIALS`).

---

## 7. DifficultÃ©s rencontrÃ©es et solutions (retour d'expÃ©rience)

| ProblÃ¨me observÃ© | Cause | Solution retenue |
|---|---|---|
| `docker inspect` â†’ **403 Forbidden** dans le pipeline | Le proxy Docker n'autorisait que quelques endpoints ; `docker-workflow` interroge aussi `/plugins` et `/info` | Activer `INFO`, `PLUGINS`, `VERSION`, `EVENTS` sur `docker-socket-proxy` |
| `MissingMethodException: Docker.build(String)` | Mauvais usage de l'API : la signature est **`docker.build(image, args)`**, et `args` doit **finir par le contexte** | `docker.build(tag, "-f app/Dockerfile --build-arg ... app")` |
| `RejectedAccessException: GroovyObject invokeMethod` | Sandbox Groovy de Jenkins sur les closures `docker{}` ; la signature dÃ©taillÃ©e contient `$` et n'est pas validable par le whitelist statique | Approbation de la signature **gÃ©nÃ©rique** `GroovyObject invokeMethod` via `init.groovy.d` |
| `inside()` sur une image inexistante au 1er build (Å“uf-poule) | Le stage de tests rÃ©utilisait l'image applicative pas encore construite | Construire d'abord une image **outil** (`docker/tools.Dockerfile`) |
| Health check KO alors que Spring Boot dÃ©marre | Le conteneur Jenkins n'est pas sur le rÃ©seau hÃ´te : `localhost:8082` n'est pas joignable depuis son namespace | Smoke test via un conteneur `curl` en `--network host` |
| POST â†’ 400 avec `-d '{"name":"..."}'` | Quoting du shell (Jenkins) + accents | Payload dans une **image jetable** (fichier JSON embarquÃ©) |
| `exec /entrypoint.sh: no such file` | Fins de ligne **CRLF** (Windows) sur un script shell | `.gitattributes` : `text eol=lf` pour `*.sh`, `Jenkinsfile`, `Dockerfile` |
| Conteneur Jenkins sans rÃ©seau / ports | RecrÃ©ation partielle due Ã  un port dÃ©jÃ  occupÃ© | Ordre de dÃ©marrage explicite (`proxy` puis `jenkins`) |

---

## 8. Limites et pistes d'amÃ©lioration

* L'image `tp30-cicd-service` est **localement** construite puis dÃ©ployÃ©e : pour un
  vrai registre, ajouter `docker.withRegistry('https://registry.hub.docker.com', 'dockerhub-cred') { image.push() }`.
* Le site ngrok change d'URL Ã  chaque redÃ©marrage (offre gratuite) : il faut
  mettre Ã  jour le webhook GitHub.
* Production : conserver la sandbox, signer les artefacts, utiliser un `Deployment`
  Kubernetes (cf. TP 31/33) et un vrai registre.
