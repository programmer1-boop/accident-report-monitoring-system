# Accident Report and Monitoring System (ARMS) - Project & Database Audit

## 1. Project Architecture Overview
The **Accident Report and Monitoring System (ARMS)** for Valencia City, Bukidnon consists of two main tiers:
- **Android Client (`app/`)**: Pure Java / Android app using Retrofit + OkHttp for REST API communication, JWT authentication (`JwtAuthInterceptor`, `SessionManager`), and Firebase Cloud Messaging (`ArmsFirebaseMessagingService`). There is no local Room/SQLite database for persistence; all records are fetched from and synchronized with the backend database.
- **Backend Server (`backend/`)**: Node.js (Express.js) REST API located in the `backend/` directory.
- **Database Engine**: **PostgreSQL** relational database accessed via Node.js `pg` pool (`backend/src/config/db.js`).

---

## 2. Database Connection Check
### How Connection Works
1. The Android app makes HTTP REST calls to endpoints defined in [`ArmsApiService.java`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/app/src/main/java/com/example/accidentreportandmonitoringsystem/network/ArmsApiService.java) and [`ApiClient.java`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/app/src/main/java/com/example/accidentreportandmonitoringsystem/remote/ApiClient.java).
2. The Node.js backend handles these requests and queries the PostgreSQL database using the connection pool configuration in [`backend/src/config/db.js`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/backend/src/config/db.js) and credentials in [`backend/.env`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/backend/.env).

### Current Status: 🔴 **Not Connected / Service Offline**
- When running API smoke tests against `http://localhost:5000/api`, the request failed with `fetch failed`.
- **Reason**: The Node.js backend server is not currently running, and PostgreSQL must be running and populated with migrations.

---

## 3. What is Missing or Required for Full Database Connectivity

| Component | Status / Requirement | Action Required |
| :--- | :--- | :--- |
| **PostgreSQL Server** | Needs to be installed and running | Ensure PostgreSQL 13+ service is running on port `5432`. |
| **Database Instance (`arms_db`)** | Needs creation | Create the database: `CREATE DATABASE arms_db;` |
| **Database Schema / Tables** | Migration required | Run migration script [`001_initial_schema.sql`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/backend/migrations/001_initial_schema.sql) (`profiles`, `user_credentials`, `responder_teams`, `incidents`, `incident_media`, `incident_assignments`, etc.). |
| **Backend Environment (`.env`)** | Configured in template | Verify [`backend/.env`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/backend/.env) contains correct `PGPASSWORD` and credentials. |
| **Backend Server Process** | Not running | Start the backend server: `cd backend && npm install && npm start`. |
| **Android Network Config** | Base URL / Emulator IP | Ensure Android app points to correct backend URL (e.g. `http://10.0.2.2:5000/` for emulator or local machine IP). |
| **Firebase (`google-services.json`)** | Optional for push notifications | Place `google-services.json` in `app/` if FCM push notifications are needed. |

---

## 4. Summary of Files Checked
- **Android Activities & Fragments**: 30+ activities and fragments covering Citizen, Responder, and Admin portals (`ReportAccidentActivity.java`, `CitizenDashboardActivity.java`, `ResponderDashboardActivity.java`, `AdminDashboardActivity.java`, etc.).
- **Network & API**: [`RetrofitClient.java`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/app/src/main/java/com/example/accidentreportandmonitoringsystem/network/RetrofitClient.java), [`ArmsApiService.java`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/app/src/main/java/com/example/accidentreportandmonitoringsystem/network/ArmsApiService.java), [`ApiClient.java`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/app/src/main/java/com/example/accidentreportandmonitoringsystem/remote/ApiClient.java).
- **Backend & Database**: [`db.js`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/backend/src/config/db.js), [`001_initial_schema.sql`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/backend/migrations/001_initial_schema.sql), [`server.js`](file:///C:/Users/ACER/AndroidStudioProjects/ACCIDENTREPORTANDMONITORINGSYSTEM/backend/src/server.js).
