# GCP Deployment Cost Estimate

## Status

This is a **cost estimate only** — nothing described here is deployed. It prices out the Cloud
Run + Cloud SQL architecture that was designed during Phase 9 planning (Phase 9's implementation
was subsequently cancelled). Use this to decide whether/how to proceed with an actual deployment.

Pricing below is current as of **December 2026**, region **us-central1** (Iowa — GCP's cheapest
"Tier 1" region and a reasonable default; actual prices are the same across all Tier 1 US regions).
GCP pricing changes over time — treat these as estimates, not a quote, and check
[cloud.google.com/run/pricing](https://cloud.google.com/run/pricing) and
[cloud.google.com/sql/pricing](https://cloud.google.com/sql/pricing) before committing budget.

## Architecture being priced

- **Backend**: Cloud Run service (Spring Boot container) + Cloud SQL Auth Proxy as a sidecar
  container in the same service.
- **Web app**: Cloud Run service (nginx serving the built React admin app as static files).
- **Database**: Cloud SQL for PostgreSQL, single instance.
- **Artifact Registry**: stores both Docker images.
- **Secret Manager**: holds `DB_PASSWORD`, `JWT_SECRET`, `MAIL_PASSWORD`, `WHATSAPP_ACCESS_TOKEN`.
- **Mobile app**: not deployed to GCP — it is an Expo Go app installed on salesmen's phones, not a
  server workload, so it has no hosting cost.

Traffic assumption throughout: this is a **single SME business** (Zeeshan Industry) — a handful of
salesmen on the mobile app plus a few office/admin users on the web app, not a public consumer
product. Realistic volume: low thousands of API requests per day, not per second.

## The one cost that does not depend on traffic: Cloud SQL

A database instance runs 24/7 regardless of how many requests arrive, so this is the floor of the
monthly bill no matter how light actual usage is.

| Tier | Specs | Monthly cost (no HA, 10GB SSD) | Notes |
|---|---|---|---|
| `db-g1-small` (shared-core) | 0.5 vCPU, 1.7GB RAM | **~$27-28/mo** ($25.55 instance + ~$1.70 storage) | Google explicitly says this tier is **not covered by the Cloud SQL SLA** — "suits development rather than production," not recommended for real business data. |
| `db-custom-1-3840` (dedicated-core) | 1 vCPU, 3.75GB RAM | **~$50-51/mo** ($30.15 vCPU + $19.16 memory + ~$1.20 storage) | **Recommended** — dedicated core, covered by Cloud SQL's SLA, appropriate for real sales/invoicing data. |

Adding **High Availability** (a standby replica in a second zone, protects against a zone outage)
roughly **doubles** the instance cost — e.g. `db-custom-1-3840` with HA is closer to **~$95-100/mo**.
For a single business running day-to-day sales operations (not a 24/7 mission-critical service),
starting **without HA** is a reasonable initial choice; revisit once the business depends on this
system continuously.

**Cost-reduction option**: Cloud SQL committed-use discounts bring `db-custom-1-3840`'s instance
cost from $30.15 down to ~$23 (1-year commit) or ~$15 (3-year commit) for the vCPU portion alone.
Worth doing only once usage is stable and the deployment is confirmed to be staying — not upfront.

## Backup and disaster recovery

Not optional for a system of record for real sales/invoicing data — this is what protects the
business if the database is ever corrupted, a bad migration runs, or someone fat-fingers a delete.

**Automated daily backups + point-in-time recovery (recommended baseline, same zone/region as the
primary instance)**:
- Backup storage costs **~$0.08-0.11 per GiB-month** of actual backup data retained — separate
  from the live database's own storage.
- Point-in-time recovery (restore to any specific minute, not just the last daily snapshot) is
  included at no extra charge for a 7-day window on Cloud SQL Enterprise edition (35 days on
  Enterprise Plus, a pricier edition not otherwise needed here).
- For this app's realistic size (10GB live database, moderate daily change volume from posting
  sales/invoices/payments), 7 days of retained backups realistically lands around **$2-5/month** —
  small, but a real line item, not zero.
- **This protects against**: accidental data deletion/corruption, a bad deploy, a bug that
  corrupts rows — restorable to any point in the last 7 days. It does **not** protect against an
  entire GCP region going down, since both the primary instance and its backups live in the same
  region by default.

**Cross-region disaster recovery (optional, only worth it if the business cannot tolerate the
primary GCP region being unreachable for hours)**:
- *Cross-region backups*: replicate backup snapshots to a second region. Same per-GB backup rate
  as above, plus cross-region data transfer for the replication itself — call it roughly
  **another $2-5/month** at this database's size, i.e. backups effectively double to ~$5-10/month
  total. Restoring still means spinning up a new instance from a backup (minutes of downtime, not
  instant failover).
- *Cross-region read replica, promotable to primary on failover*: a second, continuously-running
  Cloud SQL instance in another region, kept in sync in real time. This is effectively a **second
  full database instance cost** (~$50/month more at the recommended `db-custom-1-3840` tier) in
  exchange for near-instant failover instead of a restore-from-backup. For a single SME business
  running day-to-day sales operations (not a service with contractual uptime SLAs to customers),
  this is very likely overkill to start — the cheaper cross-region-backups option, or even just
  the same-region automated backups, is a reasonable starting posture.

**Cheap do-it-yourself supplement worth considering regardless**: a scheduled `pg_dump` (e.g. a
nightly cron job or Cloud Scheduler + Cloud Run job) exporting to a Cloud Storage bucket in
Coldline or Archive storage class costs **$0.0044-0.0012 per GiB-month** — a few cents a month for
this database's size. This is not a substitute for Cloud SQL's own point-in-time recovery (a plain
SQL dump can't restore to an arbitrary minute), but it is an extremely cheap, simple, provider-
independent extra copy of the data that survives even a full Cloud SQL account/project-level
incident, not just a region outage.

## Cloud Run (backend + web app): likely near-zero for this traffic level

Cloud Run's **free tier is generous and pools across all services in a project**: 180,000
vCPU-seconds, 360,000 GiB-seconds, and 2,000,000 requests per month, every month, free.

Working the math for a realistic month at this business's scale — say 300,000 total API requests
across both services, each taking roughly 200ms of actual CPU time at 1 vCPU / 512MB:

- vCPU-seconds used: 300,000 × 0.2s = **60,000** (well under the 180,000 free allotment)
- GiB-seconds used: 300,000 × 0.2s × 0.5GB = **30,000** (well under the 360,000 free allotment)
- Requests: 300,000 (well under the 2,000,000 free allotment)

**At this traffic level, Cloud Run compute cost is realistically $0/month**, with the only
tradeoff being an occasional cold-start delay (a few seconds) the first time a service receives a
request after sitting idle — acceptable for an internal sales tool. This assumes the default
scale-to-zero behavior (no `min-instances` set).

**If cold starts are not acceptable** (e.g. salesmen complain about a slow first load each
morning), setting `--min-instances=1` on the backend keeps one instance always warm — but this
switches that instance to continuous (instance-based) billing for its entire lifetime, not just
while handling requests:

- 1 vCPU running 24/7: 730 hours × 3600s × $0.000018/vCPU-sec ≈ **$47/month**
- 1 GiB memory running 24/7: 730 hours × 3600s × $0.000002/GiB-sec ≈ **$5/month**
- **≈ $52/month extra**, on top of the Cloud SQL cost above, minus whatever the pooled free tier
  still offsets.

This is a genuine cost/latency tradeoff to decide deliberately, not a default to silently enable.

## Everything else: negligible

| Item | Estimated cost | Why |
|---|---|---|
| Artifact Registry (2 Docker images) | **$0-0.20/mo** | First 0.5GB/month free; $0.10/GB beyond that. Two small images (a JRE-based backend image, a tiny nginx image) likely fit in or barely exceed the free tier. |
| Secret Manager (4 secrets) | **$0/mo** | Free tier covers 6 active secret versions + 10,000 access operations/month. This app needs 4. |
| Networking egress | **$0-2/mo** | First 1GB/month of internet egress from North America is free; this app's actual response payloads (JSON, occasional PDF) at this traffic level stay small. |
| Workload Identity Federation (CI/CD auth) | **$0** | An IAM feature, not billed. |
| GitHub Actions | **$0** | Already in use for CI; free tier minutes comfortably cover this project's workflows. |

## Total estimated monthly cost

| Scenario | Cloud SQL | Backups | Cloud Run | Other | **Total** |
|---|---|---|---|---|---|
| **Lean** (recommended starting point): dedicated-core DB, no HA, same-region backups, Cloud Run scale-to-zero | ~$51 | ~$3 | ~$0 | ~$1 | **~$55/month** |
| **Resilient**: dedicated-core DB with HA, cross-region backups, backend always-warm (`min-instances=1`) | ~$100 | ~$8 | ~$52 | ~$1 | **~$161/month** |
| **Minimum viable** (dev/staging only, not for real business data): shared-core DB, same-region backups, scale-to-zero | ~$28 | ~$1 | ~$0 | ~$1 | **~$30/month** |

## Recommendation

Start with the **Lean** scenario (~$55/month): a dedicated-core Cloud SQL instance (real production
SLA, appropriate for actual sales/invoicing data) without HA, same-region automated backups with
7-day point-in-time recovery, and Cloud Run left at its default scale-to-zero behavior. At this
business's realistic traffic level, that keeps Cloud Run itself essentially free and makes Cloud
SQL plus its backups the only real line items. Revisit HA, cross-region DR, and `min-instances=1`
later if/when uptime, disaster-recovery, or cold-start requirements justify the roughly 3x cost
increase.

## What is not included in this estimate

- A custom domain / managed SSL certificate (Cloud Run's own `*.run.app` URLs include free HTTPS;
  a custom domain via Cloud Run domain mapping has no extra GCP charge, but a domain name itself
  is purchased elsewhere, e.g. ~$12-20/year from a registrar).
- Any GCP support plan (Basic support is free; paid tiers start around $29/month and up if ever
  needed).
- One-time engineering time to actually complete the deployment (this phase was cancelled before
  that work was done).
