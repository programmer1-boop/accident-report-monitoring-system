# ARMS Production Deployment & Security Guide (Phase 10)
**Project:** Accident Reports and Monitoring System (Valencia City, Bukidnon, Philippines)

---

## 1. Environment & Secrets Security
- Set `NODE_ENV=production` and configure `JWT_SECRET` in `backend/.env` or the deployment secret manager. It must contain at least 32 bytes; never commit it.
- Apply `backend/migrations/001_initial_schema.sql` to PostgreSQL before starting the API; it includes persistent responder live-location storage.
- Development seed accounts and local fallback authentication are disabled in production. Provision the initial administrator and responder accounts through a controlled database/bootstrap process before opening the service to users.
- Demo buttons and offline login fallbacks are available only in debug builds. Cached profile records no longer retain plaintext passwords.
- Citizen-selected responder agencies are requests only; a super-admin dispatch is required before an agency can view or update the incident.
- Password recovery is not production-ready until an email/SMS delivery provider is configured; the production endpoint currently fails closed.

## 2. HTTPS & Android Network Security
- Deploy the Node.js API behind an HTTPS reverse proxy (Nginx or Caddy with TLS/Let's Encrypt).
- Configure the release API URL at build time; it must be HTTPS and end in `/api`:
  ```powershell
  $env:ARMS_API_BASE_URL = "https://your-domain.gov.ph/api"
  .\gradlew.bat :app:assembleRelease
  ```
  Alternatively, pass `-PARMS_API_BASE_URL=https://your-domain.gov.ph/api`.
- Release builds fail when this URL is missing or not HTTPS. Cleartext traffic is enabled only in the debug manifest for emulator development.

## 3. PostgreSQL Backups & Recovery
- **Daily Backup (`pg_dump`):**
  ```powershell
  pg_dump -U postgres -d arms_db -F c -f arms_db_backup.dump
  ```
- **Restore (`pg_restore`):**
  ```powershell
  pg_restore -U postgres -d arms_db -c arms_db_backup.dump
  ```

## 4. Media Retention & Access Controls
- Uploaded incident evidence images are stored in `backend/uploads/`.
- `/uploads/:filename` requires authentication. Citizens can retrieve only their own report media; responders need an active assignment to the incident; super-admins can access all evidence.
- Configure a retention/archival policy (e.g. archive resolved incident media older than 90 days).

## 5. Valencia City Authority Routing Validation
Confirm responder routing rules and station coordinates with local agencies prior to deployment:
- **CDRRMO:** Valencia City Disaster Risk Reduction and Management Office
- **BFP:** Bureau of Fire Protection — Valencia Station
- **PNP:** Philippine National Police — Valencia Station
- **MEDICAL_EMS:** Valencia City Health Office / Valencia City Hospital Medical Unit
