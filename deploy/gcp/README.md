# Garuda on GCP: Stage 1 pilot (one VM)

The same Docker Compose stack you run locally, on one Compute Engine VM in Mumbai, with Caddy in front for HTTPS on
your domain. Sized for the free trial ($300 for 90 days): about **US$100–130 a month** for the VM, disk and static
IP; Azure OpenAI is billed separately.

**This is a private pilot, not production.** The production checks are not met yet (managed KMS and secrets, an
alert channel: `docs/operations/production-deployment.md`), so: your own and test projects only, no real client
documents, and keep the pilot lock (below) on if anyone outside your team might find the address. Stage 2 (Cloud
KMS and Secret Manager adapters, Cloud SQL, the sandbox on its own VM) makes it production-ready.

What runs where: everything in Docker on the VM. Only Caddy listens on the internet (ports 80 and 443); the
database, API, worker and Developer-agent sandbox are reachable only inside Docker.

## 1. Create the VM (on your Mac, with the gcloud CLI, or in Cloud Shell)

Install the CLI (`brew install --cask google-cloud-sdk`) or open Cloud Shell from the console, then:

```bash
gcloud auth login
gcloud config set project YOUR_PROJECT_ID
gcloud config set compute/region asia-south1
gcloud config set compute/zone asia-south1-a
gcloud services enable compute.googleapis.com storage.googleapis.com
```

A static IP, so the domain keeps pointing at the VM:

```bash
gcloud compute addresses create garuda-ip --region=asia-south1
gcloud compute addresses describe garuda-ip --region=asia-south1 --format='value(address)'
```

The VM: 4 vCPU, 16 GB memory, 60 GB SSD-backed disk, Ubuntu 24.04:

```bash
gcloud compute instances create garuda-pilot \
  --machine-type=e2-standard-4 \
  --image-family=ubuntu-2404-lts-amd64 --image-project=ubuntu-os-cloud \
  --boot-disk-size=60GB --boot-disk-type=pd-balanced \
  --address=garuda-ip --tags=garuda-web \
  --scopes=storage-rw
```

Allow web traffic (SSH is already allowed by the default network; you can restrict it to your IP later):

```bash
gcloud compute firewall-rules create garuda-web --allow=tcp:80,tcp:443,udp:443 --target-tags=garuda-web
```

Daily disk snapshots, kept 7 days (a second safety net besides the database dumps):

```bash
gcloud compute resource-policies create snapshot-schedule garuda-daily \
  --region=asia-south1 --daily-schedule --start-time=21:00 --max-retention-days=7
gcloud compute disks add-resource-policies garuda-pilot --resource-policies=garuda-daily --zone=asia-south1-a
```

Optional, for off-VM database backups: a bucket in the same region (only the dumps go there, a few MB each).

```bash
gcloud storage buckets create gs://YOUR_PROJECT_ID-garuda-backups --location=asia-south1 --uniform-bucket-level-access
```

## 2. Point your domain at the VM

At your domain registrar (or DNS provider), add an **A record**: for example `garuda.yourdomain.com` → the static IP
from step 1. Check it before going on (it can take a few minutes to an hour):

```bash
dig +short garuda.yourdomain.com
```

## 3. Set up the VM

```bash
gcloud compute ssh garuda-pilot
```

On the VM, get the code (your repository is private: use a GitHub fine-grained token with read access to it, or an
SSH deploy key), then run the setup script:

```bash
git clone https://github.com/tony079/agentic-sdlc-platform.git ~/garuda
cd ~/garuda && git checkout feature/garuda-platform
bash deploy/gcp/vm-setup.sh
exit
```

Log back in (`gcloud compute ssh garuda-pilot`) so docker works without sudo.

## 4. Configuration

On the VM, in `~/garuda`, create `.env` from the example and fill it in. Generate **new** secrets for the cloud;
do not reuse the ones from your Mac unless you are moving your data across (step 7).

```bash
cd ~/garuda
cp .env.example .env
nano .env
```

Set at least:

| Setting | Value |
|---|---|
| `GARUDA_DOMAIN` | `garuda.yourdomain.com` (no https://) |
| `ACME_EMAIL` | your email, for certificate notices |
| `SDLC_DEV_SEED` | `false` |
| `POSTGRES_PASSWORD`, `SDLC_DB_*_PASSWORD`, `SDLC_DEVBOX_TOKEN` | long random values: `openssl rand -hex 24` |
| `SDLC_STORAGE_KEY`, `SDLC_MFA_KEY` | `openssl rand -base64 32` each. **Keep a copy somewhere safe: without the storage key, stored documents cannot be decrypted** |
| `SDLC_MODEL_*`, `SDLC_AZURE_OPENAI_KEY` | as on your Mac |
| `SDLC_GITHUB_ENABLED`, `SDLC_GITHUB_APP_ID`, `SDLC_GITHUB_PRIVATE_KEY_FILE` | as on your Mac; copy the App's private key file into `~/garuda/secrets/` (step below) |
| `BACKUP_BUCKET` | `gs://YOUR_PROJECT_ID-garuda-backups` if you created the bucket |

Copy the GitHub App private key from your Mac (run this on your Mac):

```bash
gcloud compute scp ./secrets/*.pem garuda-pilot:~/garuda/secrets/
```

Then on the VM: `chmod 600 ~/garuda/.env ~/garuda/secrets/*`.

If you use email sign-in links: `SDLC_MAIL_*` as on your Mac. Without them, Garuda shows copy-links instead.

## 5. Start

On the VM, in `~/garuda` (the first build takes 10–15 minutes):

```bash
docker compose -f docker-compose.yml -f deploy/gcp/docker-compose.gcp.yml up -d --build
docker compose -f docker-compose.yml -f deploy/gcp/docker-compose.gcp.yml ps
```

Open `https://garuda.yourdomain.com`. Caddy gets the certificate on the first visit (a few seconds). If it fails,
`docker compose -f docker-compose.yml -f deploy/gcp/docker-compose.gcp.yml logs caddy` says why (usually the DNS
record is not there yet, or the firewall rule is missing).

Tip: save typing with an alias on the VM:

```bash
echo "alias dc='docker compose -f docker-compose.yml -f deploy/gcp/docker-compose.gcp.yml'" >> ~/.bashrc && source ~/.bashrc
```

## 6. Accounts

No accounts exist on a fresh database. Create the Garuda staff administrators and your organisation exactly as you
did locally (`docs/operations/local-development.md`, "Staff accounts"), using `dc run --rm ...` instead of
`docker compose run --rm ...`. Sign-in for staff is at `/staff/login`.

## 7. Optional: move your data from your Mac

To keep REQ-000003 and everything else, instead of starting fresh:

1. On the Mac, dump the database and pack the document store:
   ```bash
   docker compose exec -T db pg_dump -U postgres -d sdlc -Fc > garuda.dump
   docker run --rm -v sdlc-platform_doc-store:/d -v "$PWD":/out alpine tar czf /out/doc-store.tgz -C /d .
   gcloud compute scp garuda.dump doc-store.tgz garuda-pilot:~/
   ```
2. On the VM, set **the same** `SDLC_STORAGE_KEY` and `SDLC_MFA_KEY` as on the Mac in `.env` (documents and
   authenticator secrets are encrypted with them), start only the database, restore, then start everything:
   ```bash
   dc up -d db
   dc exec -T db pg_restore -U postgres -d sdlc --clean --if-exists < ~/garuda.dump
   docker run --rm -v sdlc-platform_doc-store:/d -v ~/:/in alpine tar xzf /in/doc-store.tgz -C /d
   dc up -d --build
   ```
   The database role passwords live in the dump's roles only if you created them the same way; if sign-in to the
   database fails, set the `SDLC_DB_*_PASSWORD` values on the VM to the ones from your Mac.

## Extra lock (recommended during the pilot)

A browser password prompt in front of Garuda's own sign-in, so nobody who finds the address can even see the login
page. On the VM:

```bash
docker run --rm caddy:2.8-alpine caddy hash-password --plaintext 'choose-a-long-password'
```

Put `PILOT_USER=yourname` and `PILOT_PASSWORD_HASH=<the hash>` in `.env` (wrap the hash in single quotes), remove the
`#` on the three `basic_auth` lines in `deploy/gcp/Caddyfile`, then `dc up -d caddy`.

## Day to day

| Task | Command (on the VM, in `~/garuda`) |
|---|---|
| Update to the latest code | `git pull && dc up -d --build` |
| Status | `dc ps` |
| Logs | `dc logs -f --tail=200 worker` (or `api`, `caddy`) |
| Backup now | `bash deploy/gcp/backup.sh` |
| Restart one service | `dc restart worker` |
| Stop everything (keeps data) | `dc down` |

To stop spending while you do not need it: `gcloud compute instances stop garuda-pilot` (the disk, snapshots and
static IP still cost a little; start again with `instances start`).
