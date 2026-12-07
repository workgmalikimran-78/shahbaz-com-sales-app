# GCP Deployment

The backend and web admin app are live on Google Cloud Run. This documents the actual deployed
infrastructure and, most importantly, **how to ship a code change** to it. For cost projections
see [GCP_DEPLOYMENT_COST_ESTIMATE.md](GCP_DEPLOYMENT_COST_ESTIMATE.md) (the architecture
described there is what's actually running, not just a proposal).

## Live infrastructure

| Resource | Value |
|---|---|
| GCP project | `zeeshan-sales-app` |
| Region | `us-central1` |
| Backend service | Cloud Run `sales-backend` — https://sales-backend-1090360563748.us-central1.run.app |
| Web app service | Cloud Run `sales-web` — https://sales-web-1090360563748.us-central1.run.app |
| Database | Cloud SQL for PostgreSQL `zeeshan-sales-db` (`db-g1-small`, daily backups + PITR) |
| Artifact Registry | Docker repo `sales-app` in `us-central1` |
| Secrets | `DB_PASSWORD`, `JWT_SECRET`, `MAIL_PASSWORD`, `WHATSAPP_ACCESS_TOKEN` (Secret Manager) |
| Backend runtime SA | `sales-backend-run@zeeshan-sales-app.iam.gserviceaccount.com` |

The backend's Cloud Run service definition (env vars, secrets, the `cloud-sql-proxy` sidecar) is
checked into [infrastructure/deployment/cloud-run-backend.yaml](../infrastructure/deployment/cloud-run-backend.yaml)
— that file is the source of truth; keep it in sync with anything changed imperatively via
`gcloud run services update`.

## Deploying a backend code change

1. **Build and push the image** (uses `backend/cloudbuild.yaml`, which enables BuildKit — the
   plain default Cloud Build builder can't handle the Dockerfile's `--mount=type=cache`):

   ```bash
   cd backend
   gcloud builds submit --config=cloudbuild.yaml --project=zeeshan-sales-app .
   ```

2. **Redeploy the Cloud Run service** from the checked-in service definition:

   ```bash
   cd ..
   gcloud run services replace infrastructure/deployment/cloud-run-backend.yaml --region=us-central1 --project=zeeshan-sales-app
   ```

   Flyway migrations run automatically on container boot — no separate migration step.

3. **Verify:**

   ```bash
   curl https://sales-backend-1090360563748.us-central1.run.app/actuator/health
   # {"status":"UP"}
   ```

If you only changed an env var or secret reference (not code), you can skip step 1 and just
re-run step 2 after editing `cloud-run-backend.yaml`.

## Deploying a web-app code change

The backend URL is baked into the static bundle at **build time** (Vite), not read at runtime —
so it must be passed as a build arg:

```bash
cd web-app
gcloud builds submit --config=cloudbuild.yaml --project=zeeshan-sales-app \
  --substitutions=_API_BASE_URL=https://sales-backend-1090360563748.us-central1.run.app .

gcloud run deploy sales-web \
  --image=us-central1-docker.pkg.dev/zeeshan-sales-app/sales-app/web-app:latest \
  --region=us-central1 --platform=managed --port=8080 --allow-unauthenticated \
  --max-instances=3 --memory=256Mi --cpu=1 --project=zeeshan-sales-app
```

If this ever produces a **new** web-app URL (e.g. redeploying under a different service name),
add it to the backend's `CORS_ALLOWED_ORIGINS` in `cloud-run-backend.yaml` and redeploy the
backend (see above) — Cloud Run serves both a numeric (`sales-web-1090360563748...`) and a
hash-based (`sales-web-<hash>-uc.a.run.app`) URL for the same service; both need to be in the
allow-list, comma-separated.

## Updating a secret (DB password, JWT secret, SMTP, WhatsApp token)

```bash
echo -n "new-value-here" | gcloud secrets versions add MAIL_PASSWORD --data-file=- --project=zeeshan-sales-app
```

Then redeploy the backend (`gcloud run services replace ...` as above) — Cloud Run resolves a
secret's `latest` version only when a container starts, not live, so a new version alone doesn't
take effect until the next deploy.

## One-time setup (already done — reference only)

These steps provisioned the project from scratch and shouldn't need repeating unless rebuilding
the whole environment:

- `gcloud projects create zeeshan-sales-app` + link billing account, enable `run`, `sqladmin`,
  `artifactregistry`, `secretmanager`, `cloudbuild`, `iam` APIs.
- `gcloud artifacts repositories create sales-app --repository-format=docker --location=us-central1`
- `gcloud sql instances create zeeshan-sales-db --database-version=POSTGRES_16 --edition=ENTERPRISE --tier=db-g1-small --region=us-central1 ...` (public IP — the `cloud-sql-proxy` sidecar talks to it over the Cloud SQL Admin API, not a VPC connector) + `gcloud sql databases create sales_db` + `gcloud sql users create sales_app`.
- Dedicated runtime service account (`sales-backend-run`) with `roles/cloudsql.client` and
  `roles/secretmanager.secretAccessor` on each secret.
- `gcloud run services add-iam-policy-binding sales-backend --member=allUsers --role=roles/run.invoker`
  (and the same for `sales-web`) — both services are public at the Cloud Run layer; the app's own
  JWT auth/RBAC is what actually gates access.
- A $50/month budget alert on the project (50/90/100% thresholds).

## After first deploy: rotate the seeded superadmin credential

The Flyway seed migration creates a `superadmin` account with a publicly-documented dev password
(`ChangeMe123!`). If this is ever redeployed against a **fresh** database, log in once and either
change that password or create a new admin account and deactivate the seeded one before leaving
the service reachable unattended — see `backend/src/main/resources/db/migration/V9__seed_superadmin_and_demo_user.sql`.
