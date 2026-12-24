# TP 30 — Pipeline CI/CD avec Jenkins, GitHub, Docker et ngrok

Microservice Spring Boot livré par un pipeline d'intégration et de déploiement continus.

```
git push → GitHub → webhook → ngrok → Jenkins → tests → image Docker → déploiement → smoke test
```

📄 **Rapport complet : [docs/RAPPORT-TP30.md](docs/RAPPORT-TP30.md)**

## Preuves d'exécution (build #2 — SUCCESS, 5 min 29 s)

### Vue du build dans Jenkins
![Build Jenkins](docs/screenshots/tp30-jenkins-build.png)

Résultat **Success**, commit `f9c2106` de la branche `tp30/lab`, « Tests (no failures) ».

### Tests unitaires (4/4)
![Rapport de tests](docs/screenshots/tp30-tests.png)

### Fin de la console : smoke test et verdict
![Console Jenkins](docs/screenshots/tp30-console.png)

### Détail des étapes

| Étape | Statut | Durée |
|---|---|---|
| Checkout | ✅ | 1,1 s |
| Tests & couverture | ✅ | 161,8 s |
| Docker build | ✅ | 131,8 s |
| Déploiement | ✅ | 2,4 s |
| Smoke test | ✅ | 16,2 s |

Smoke test : `{"id":1,"name":"Produit CI/CD","price":42.0}` sur `/api/products`.

## Architecture

```
 Développeur            GitHub               Internet            Hôte Docker
┌──────────────┐    ┌──────────────┐    ┌──────────────┐    ┌─────────────────────────┐
│ git push     │───▶│ tp30-cicd    │───▶│ webhook HTTP │───▶│ ngrok ──▶ Jenkins :8080  │
│ tp30/lab     │    │              │    │ /github-     │    │   ├─ mvn verify (tests)  │
└──────────────┘    └──────────────┘    │  webhook/    │    │   ├─ docker build        │
                                        └──────────────┘    │   ├─ docker run  :8082   │
                                                            │   └─ smoke test          │
                                                            └─────────────────────────┘
```

| Élément | Rôle | Port |
|---|---|---|
| `tp30-cicd-service` | microservice Spring Boot 3 / Java 17 | 8082 (déploiement) |
| Jenkins (conteneur) | orchestration du pipeline | 8081 → 8080 |
| `docker-socket-proxy` | accès restreint au moteur Docker de l'hôte | interne 2375 |
| ngrok | expose Jenkins publiquement (webhooks) | interface 4040 |

## Démarrage

```powershell
cd tp30-cicd
copy .env.example .env                 # 1. renseigner NGROK_AUTHTOKEN
.\scripts\start.ps1                    # 2. proxy + Jenkins + ngrok
```

* Jenkins : <http://localhost:8081> (admin / admin) → job `tp30/tp30-pipeline` → *Build Now*
* URL publique ngrok (webhook GitHub) : `docker compose logs -f ngrok`

## Commandes utiles

| Commande | Effet |
|---|---|
| `.\scripts\start.ps1` | démarre la stack et attend que Jenkins soit prêt |
| `.\scripts\local-ci.ps1` | rejoue le pipeline sans Jenkins (tests → image → smoke test) |
| `.\scripts\stop.ps1` | arrête la stack (`-Purge` supprime aussi les images) |
| `mvn -f app/pom.xml clean verify` | tests unitaires + rapport JaCoCo |

## Configuration (`.env`)

| Variable | Description |
|---|---|
| `NGROK_AUTHTOKEN` | token ngrok (obligatoire pour le tunnel) |
| `TP30_REPO_URL` | URL du dépôt cloneable par Jenkins |
| `TP30_REPO_BRANCH` | branche construite (défaut `tp30/lab`) |