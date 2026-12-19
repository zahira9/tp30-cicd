# TP 30 — Pipeline CI/CD avec Jenkins, GitHub, Docker et ngrok

Microservice Spring Boot livré par un pipeline d'intégration et de déploiement continus.

```
git push → GitHub → webhook → ngrok → Jenkins → tests → image Docker → déploiement → smoke test
```

📄 **Rapport complet : [docs/RAPPORT-TP30.md](docs/RAPPORT-TP30.md)**

## Démarrage rapide

```powershell
copy .env.example .env                 # 1. renseigner NGROK_AUTHTOKEN
docker compose up -d --build docker-proxy jenkins
```

* Jenkins : <http://localhost:8081> (admin / admin) → job `tp30/tp30-pipeline` → *Build Now*
* URL publique ngrok (webhook GitHub) : `docker compose logs -f ngrok`

## Commandes utiles

| Commande | Effet |
|---|---|
| `.\scripts\start.ps1` | démarre proxy + Jenkins + ngrok et attend que Jenkins soit prêt |
| `.\scripts\local-ci.ps1` | rejoue le pipeline en local : `mvn verify` → image → smoke test |
| `.\scripts\stop.ps1` | arrête la stack (`-Purge` supprime aussi les images) |
| `mvn -f app/pom.xml clean verify` | tests unitaires + rapport JaCoCo |
| `curl localhost:8082/api/hello` | vérifie un déploiement manuel |

## État de validation

| Contrôle | Résultat |
|---|---|
| Tests unitaires (`mvn verify`) | ✅ 4/4 |
| Image applicative | ✅ construite et démarrée |
| `/actuator/health` | ✅ `UP` |
| `POST`/`GET` `/api/products` | ✅ 201 / 200 |
| Pipeline Jenkins #6 | ✅ **SUCCESS** (6 étapes, 139 s) |

## Configuration (`.env`)

| Variable | Description |
|---|---|
| `NGROK_AUTHTOKEN` | token ngrok (obligatoire pour le tunnel) |
| `TP30_REPO_URL` | URL du dépôt cloneable par Jenkins |
| `TP30_REPO_BRANCH` | branche construite (défaut `tp30/lab`) |
