# Mobile-Based Accident Reporting System for Valencia City, Bukidnon

## 1. Project Overview
The **Mobile-Based Accident Reporting System for Valencia City, Bukidnon** is a mobile application developed using **Android Studio** and **Pure Java**. The system uses a **Node.js (Express.js) REST API** as its backend, a **PostgreSQL** relational database for data management, JWT-based authentication, server-side file storage for accident photos, and Firebase Cloud Messaging (FCM) solely for delivering push notifications.

The system allows citizens to report road accidents by providing accident details, photos, and real-time location information. Once submitted, the report can be monitored and handled by the appropriate emergency agency.

### Emergency Respondent Roles
* **Philippine National Police (PNP)**
* **Philippine Red Cross – Emergency Medical**
* **Valencia City Fire Station**
* **Valencia Medical Center**

A **Super Admin** monitors and manages the entire ecosystem, including users, accident reports, emergency respondents, response activities, and audit logs.

---

## 2. Development Technologies

| Component | Technology |
| :--- | :--- |
| **Development Environment** | Android Studio |
| **Programming Language** | Pure Java |
| **Platform** | Android |
| **User Interface** | XML Layouts + Java |
| **Backend / API Server** | Node.js with Express.js (RESTful API) |
| **Android Networking** | Retrofit + OkHttp (JSON over HTTPS) |
| **Authentication** | JSON Web Tokens (JWT) + bcrypt password hashing |
| **Database** | PostgreSQL (accessed through node-postgres `pg`) |
| **File/Image Storage** | Server-side file storage (Multer upload middleware) |
| **Notifications** | Firebase Cloud Messaging (FCM), sent by Node.js via `firebase-admin` |
| **Location Services** | Android Location Services |
| **Maps Integration** | Google Maps SDK for Android |
| **Access Control** | Role-Based Access Control (RBAC) |

> **Important Note:**
> * The Android app is strictly built using **Pure Java**.
> * **Kotlin** will not be used in the Android app.
> * The backend is built with **Node.js (JavaScript)** and the database is **PostgreSQL**.
> * The Android app never connects to PostgreSQL directly; all data goes through the REST API.

### Core Stack Summary
* **Android Studio**
* **Pure Java**
* **XML**
* **Node.js (Express.js)**
* **PostgreSQL**
* **Firebase Cloud Messaging (push only)**
* **Google Maps**

---

## 3. User Roles
The system contains six account types grouped into three primary tiers:

1. **Main User**
   * Citizen / Reporter
2. **Emergency Respondents** *(Each agency supports **Head Accounts** and **Member Accounts**)*
   * Philippine National Police (PNP) — `HEAD` & `MEMBER`
   * Philippine Red Cross – Emergency Medical — `HEAD` & `MEMBER`
   * Valencia City Fire Station — `HEAD` & `MEMBER`
   * Valencia Medical Center — `HEAD` & `MEMBER`
3. **Administrator**
   * Super Admin

Each role is equipped with a tailored dashboard, specific operational functions, and role-based permissions. Inside each of the four responder agencies, **Head Accounts (`HEAD`)** can create **Member Accounts (`MEMBER`)** or additional **Head Accounts (`HEAD`)** for their agency roster and can assign any agency member to any accident report.

> **Two entry points:** The app separates **Citizen / Resident** access from **Emergency Responder** access (PNP, Red Cross, Fire Station, Medical Center). Citizens have their own login and registration page. Emergency Responders have their own login page that opens an agency-specific dashboard. The Super Admin signs in through the Emergency Responder login page (staff portal) and is routed to the Admin Dashboard.

---

## 4. Authentication System
The app has **two separate entry points** reached from a Welcome screen: one for **Citizens / Residents** and one for **Emergency Responders**. Both use the same Node.js API and JWT mechanism, but they have different login pages, different account-creation rules, and different dashboards.

```text
                    WELCOME SCREEN
                          │
          ┌───────────────┴────────────────┐
          ▼                                ▼
  CITIZEN / RESIDENT              EMERGENCY RESPONDER
  Login  |  Register              Login only (no self-register)
          │                                │
          ▼                                ▼
 Node.js API (JWT Authentication)  Node.js API (JWT Authentication)
          │                                │
          ▼                                ▼
 Role must be `citizen`            Check Agency Role
          │                                │
          ▼                   ┌────────────┼─────────────┬──────────────┐
  Citizen Dashboard           ▼            ▼             ▼              ▼
                            PNP        Red Cross    Fire Station   Medical Center
                          Dashboard    Dashboard     Dashboard       Dashboard
                          (Super Admin -> Admin Dashboard, via the same responder login)
```

### 4.1 Citizen / Resident Authentication
* Has its own **Login page** (`LoginActivity`) and **Register page** (`RegisterActivity`)
* **Self-registration is allowed**: citizens create their own account using full name, email, phone, address, and password
* Citizen accounts are **active immediately** after registration
* After login, the citizen is taken to the **Citizen Dashboard**
* The citizen login accepts only accounts with the `citizen` role; responder accounts are rejected here

### 4.2 Emergency Responder Authentication & Agency Hierarchy (`HEAD` / `MEMBER`)
* Has its own **Responder Login page** (`ResponderLoginActivity`)
* **There is no public self-registration.** Initial Agency **Head Accounts (`HEAD`)** are created by the **Super Admin** after the agency's credentials are verified. Once signed in, an **Agency Head Account** can create **Member Accounts (`MEMBER`)** or additional **Head Accounts (`HEAD`)** for their own agency (`ResponderMembersActivity`) and assign any member of their agency to any accident report.
* After login, the responder is taken to **their own agency dashboard**:

| Account Role | Sub-Rank (`responder_rank`) | Dashboard Opened & Capabilities |
| :--- | :--- | :--- |
| `pnp` | `HEAD` / `MEMBER` | PNP Dashboard (`HEAD` also manages PNP roster & assigns members to reports) |
| `red_cross` | `HEAD` / `MEMBER` | Red Cross Dashboard (`HEAD` also manages Red Cross roster & assigns members) |
| `fire_station` | `HEAD` / `MEMBER` | Fire Station Dashboard (`HEAD` also manages Fire Station roster & assigns members) |
| `medical_center` | `HEAD` / `MEMBER` | Medical Center Dashboard (`HEAD` also manages Medical Center roster & assigns members) |
| `super_admin` | — | Super Admin Dashboard |

* Each responder sees only the reports assigned to their own agency, with member-level assignments clearly highlighted (`★ Assigned to You` for the assigned field member)
* The responder login accepts only responder roles; citizen accounts are rejected here

### 4.3 Responder Account Creation & Member Assignment Flow
```text
Agency submits credentials / request
              │
              ▼
Super Admin verifies the agency & creates Agency Head Account (POST /api/users, responder_rank = HEAD)
              │
              ▼
Agency Head logs in at the Responder Login page
              │
              ├──> Creates Agency Member / Head Accounts (POST /api/responder/members)
              │
              └──> Assigns any Agency Member to any Accident Report (POST /api/responder/assign-member)
                        │
                        ▼
                   Assigned Member logs in, views assigned report, & updates response status
```

### Authentication Scope (Node.js + JWT)
* Citizen registration (`POST /api/auth/register`), **citizen-only**, with passwords hashed using **bcrypt**
* Citizen login (`POST /api/auth/login`) that returns a signed **JWT** (role must be `citizen`)
* Responder login (`POST /api/auth/responder/login`) that returns a signed **JWT** including `responder_rank` (`HEAD` | `MEMBER`) and `is_agency_head`
* Responder Head account creation (`POST /api/users`), **Super Admin only**
* Agency roster account creation (`POST /api/responder/members`) and report member assignment (`POST /api/responder/assign-member`), **Agency Head (`HEAD`) or Super Admin only**
* Password reset capabilities (reset token sent by email)
* Session maintenance: the Android app stores the JWT securely and sends it in the `Authorization: Bearer <token>` header
* Role verification: the role is stored in the PostgreSQL `users` table, embedded in the JWT, and checked by RBAC middleware on every protected route, so a citizen can never open a responder dashboard, even by calling the API directly

---

## 5. Citizen / Reporter
The Citizen or Reporter is the end-user reporting road incidents.

### Key Functions
* Register an account & login
* Report an accident with:
  * Accident details (type, description, vehicles involved, injured count)
  * Multiple live camera photo/video attachments, each reviewed and added before submission (gallery selection is not used)
  * Real-time GPS location capture
* Track report status (Pending, Verified, Resolved, Rejected)
* View personal report history
* Receive push notifications on status updates
* Profile management

### Citizen Dashboard Layout
```text
┌─────────────────────────────┐
│       CITIZEN DASHBOARD     │
├─────────────────────────────┤
│ My Reports          12      │
│ Pending              3      │
│ Verified             5      │
│ Resolved             4      │
├─────────────────────────────┤
│                             │
│     🚨 REPORT ACCIDENT      │
│                             │
├─────────────────────────────┤
│ My Reports                  │
│ Accident Map                │
│ Notifications               │
│ Profile                     │
└─────────────────────────────┘
```

---

## 6. Philippine National Police (PNP)
The PNP handles law enforcement response, incident verification, and ongoing investigations.

### Key Functions
* Login and profile management
* Receive and view dispatched accident reports
* Review accident location on Google Maps and uploaded evidence photos
* Verify reported incidents
* Accept assigned incidents
* Conduct investigations and append notes
* Update incident lifecycle status
* View history and receive FCM notifications

### PNP Dashboard Layout
```text
┌─────────────────────────────┐
│        PNP DASHBOARD        │
├─────────────────────────────┤
│ New Incidents        8      │
│ Assigned Cases       5      │
│ Under Investigation  3      │
│ Completed Cases     20      │
├─────────────────────────────┤
│ Accident Reports            │
│ Assigned Incidents          │
│ Investigation               │
│ Accident Map                │
│ Incident History            │
│ Notifications               │
└─────────────────────────────┘
```

---

## 7. Philippine Red Cross – Emergency Medical
The Philippine Red Cross agency handles emergency medical care and triage response.

### Key Functions
* Login & dispatch alerts
* View casualty and injured person metrics
* Accept emergency requests and navigate to location
* Record field emergency medical assistance details
* Update response status (`RESPONDING`, `ON_SCENE`, `COMPLETED`, `REFERRED`)
* Coordinate or refer severe cases to Valencia Medical Center
* View historical records and alerts

### Red Cross Dashboard Layout
```text
┌─────────────────────────────┐
│   RED CROSS DASHBOARD       │
├─────────────────────────────┤
│ Emergency Reports    7      │
│ Pending Response     3      │
│ Responding           2      │
│ Completed            2      │
├─────────────────────────────┤
│ Emergency Reports            │
│ Active Responses             │
│ Accident Map                 │
│ Response History             │
│ Notifications                │
└─────────────────────────────┘
```

---

## 8. Valencia City Fire Station
The Fire Station agency manages vehicle extraction, rescue operations, fire hazard mitigation, and physical safety.

### Key Functions
* Login & alert monitoring
* Receive fire-related or rescue-heavy incident alerts
* Accept rescue operations and dispatch team
* Record rescue operations details and clear site hazards
* Update operational response statuses
* Review log histories and push alerts

### Fire Station Dashboard Layout
```text
┌─────────────────────────────┐
│ FIRE STATION DASHBOARD      │
├─────────────────────────────┤
│ Rescue Requests      6      │
│ Active Operations    3      │
│ Fire Incidents       2      │
│ Completed Cases     18      │
├─────────────────────────────┤
│ Rescue Requests             │
│ Active Operations           │
│ Fire Incidents              │
│ Accident Map                │
│ Response History            │
│ Notifications               │
└─────────────────────────────┘
```

---

## 9. Valencia Medical Center
The Medical Center acts as the receiving health institution for casualty processing and incoming emergency coordination.

### Key Functions
* Login & medical alert receiving
* Review incident severity, count of injured persons, and field updates
* Coordinate hospital preparation for incoming patients
* Update patient intake and medical case status
* Log case histories and maintain internal coordination records

### Medical Center Dashboard Layout
```text
┌─────────────────────────────┐
│ MEDICAL CENTER DASHBOARD    │
├─────────────────────────────┤
│ Incoming Cases       8      │
│ Medical Alerts       4      │
│ Active Cases         3      │
│ Completed Cases     25      │
├─────────────────────────────┤
│ Incoming Cases              │
│ Medical Alerts              │
│ Active Cases                │
│ Accident Map                │
│ Case History                │
│ Notifications               │
└─────────────────────────────┘
```

---

## 10. Super Admin
The Super Admin holds system-wide management privileges.

### Core Capabilities
* **User Management:**
  * View all user categories (Citizens & Respondent Agencies)
  * Verify/Approve respondent credentials
  * Activate or deactivate user accounts
  * Assign and manage RBAC roles
* **Accident Management:**
  * Global incident overview
  * Dispatch and assign incident reports to appropriate response agencies
  * Monitor active, verified, and resolved reports
* **Respondent Monitoring:**
  * Live tracking of respondent actions, agency dispatch status, and logs
* **Analytics & Reports:**
  * Generate daily, weekly, monthly, and yearly statistics
  * Location-based accident hotspots mapping
* **System Management:**
  * View audit trails and user activity logs
  * Configure system parameters and push broadcast alerts

---

## 11. Super Admin Dashboard

```text
┌────────────────────────────────────┐
│       SUPER ADMIN DASHBOARD        │
├────────────────────────────────────┤
│ Total Users              250       │
│ Accident Reports         185       │
│ Pending Reports           24       │
│ Active Incidents           8       │
│ Resolved Incidents       153       │
├────────────────────────────────────┤
│                                    │
│       ACCIDENT MONITORING MAP      │
│                                    │
├────────────────────────────────────┤
│ Recent Accident Reports            │
│                                    │
│ Report #001 - Verified             │
│ Report #002 - Investigating        │
│ Report #003 - Resolved             │
├────────────────────────────────────┤
│ User Management                    │
│ Respondent Monitoring              │
│ Accident Reports                   │
│ Reports & Statistics               │
│ Audit Logs                         │
│ System Settings                    │
└────────────────────────────────────┘
```

---

## 12. Accident Report Process

### Main Incident Lifecycle
```text
Citizen Reports Accident
          ↓
     Enter Details
          ↓
 Choose Live Photo or Video
          ↓
 Review and Add Evidence
          ↓
 Repeat as Needed
          ↓
     Get GPS Location
          ↓
     Submit Report
          ↓
  Node.js API → PostgreSQL
          ↓
    Pending Verification
          ↓
       Verified
          ↓
       Assigned
          ↓
 ┌────────┼─────────────┐
 ↓        ↓             ↓
PNP    Red Cross    Fire Station
 ↓        ↓             ↓
Police   Medical      Rescue
Action   Response     Response
 └────────┼─────────────┘
          ↓
   Valencia Medical
        Center
          ↓
      In Progress
          ↓
       Resolved
          ↓
       Archived
```

### Unverified Report Flow
```text
Report Submitted ──> Pending Verification ──> Rejected
```

---

## 13. Backend and Database Structure

The backend is a **Node.js (Express.js) REST API** and the database engine is **PostgreSQL**, a relational (SQL) database.

### System Architecture
```text
┌──────────────────┐   HTTPS / JSON    ┌────────────────────────┐   SQL (pg)   ┌──────────────┐
│  Android App     │ ────────────────> │  Node.js + Express API │ ───────────> │  PostgreSQL  │
│  (Pure Java,     │ <──────────────── │  JWT · RBAC · Multer   │ <─────────── │  Database    │
│   Retrofit)      │                   └───────────┬────────────┘              └──────────────┘
└────────▲─────────┘                               │
         │                                         ▼
         │  Push notification              Server file storage
         └──────────────  FCM  <───────────  (/uploads photos)
```

### Root Tables
* `users`
* `accident_reports`
* `responses`
* `notifications`
* `audit_logs`

### Table Relationships
| Parent | Relationship | Child |
| :--- | :--- | :--- |
| `users` | One to many | `accident_reports` (`reporter_id`) |
| `users` | One to many | `responses` (`responder_id`) |
| `users` | One to many | `notifications` (`user_id`) |
| `users` | One to many | `audit_logs` (`performed_by`) |
| `accident_reports` | One to many | `responses` (`report_id`) |
| `accident_reports` | One to many | `notifications` (`related_id`) |

### `users` Table Schema
```sql
CREATE TABLE users (
    user_id         UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name       VARCHAR(120) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,          -- bcrypt hash
    phone           VARCHAR(20),
    address         VARCHAR(255),
    role            VARCHAR(20)  NOT NULL DEFAULT 'citizen',
                    -- citizen | pnp | red_cross | fire_station | medical_center | super_admin
    responder_rank  VARCHAR(12)  DEFAULT 'HEAD',
                    -- HEAD | MEMBER (for responder agencies; NULL for citizen / super_admin)
    agency          VARCHAR(60),
    account_status  VARCHAR(15)  NOT NULL DEFAULT 'active',
                    -- pending | active | deactivated
                    -- citizens: 'active' on self-registration
                    -- responders: created by the Super Admin (not self-registered)
    profile_image   VARCHAR(255),                   -- path/URL on the server
    fcm_token       VARCHAR(255),                   -- device token for push notifications
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
```

---

## 14. Accident Reports Table

### `accident_reports` Table Schema
```sql
CREATE TABLE accident_reports (
    report_id            VARCHAR(12)      PRIMARY KEY,          -- e.g. RPT-00214 (from a sequence)
    reporter_id          UUID             NOT NULL REFERENCES users (user_id),
    reporter_name        VARCHAR(120)     NOT NULL,
    accident_type        VARCHAR(40)      NOT NULL,
    description          TEXT,
    accident_datetime    TIMESTAMPTZ      NOT NULL DEFAULT now(),  -- date and time of the accident
    location_description VARCHAR(255),
    barangay             VARCHAR(80),
    latitude             DOUBLE PRECISION NOT NULL,
    longitude            DOUBLE PRECISION NOT NULL,
    number_of_vehicles   INTEGER          NOT NULL DEFAULT 1,
    number_of_people     INTEGER          NOT NULL DEFAULT 1,
    number_of_injured    INTEGER          NOT NULL DEFAULT 0,
    image_urls           TEXT[]           NOT NULL DEFAULT '{}',
    status               VARCHAR(15)      NOT NULL DEFAULT 'PENDING',
                         -- PENDING | VERIFIED | REJECTED | ASSIGNED | IN_PROGRESS | RESOLVED | ARCHIVED
    assigned_agency      VARCHAR(60),
    assigned_responder   UUID             REFERENCES users (user_id),
    created_at           TIMESTAMPTZ      NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ      NOT NULL DEFAULT now()
);
```

---

## 15. Responses, Notifications, and Audit Logs Tables

### `responses` Table Schema
```sql
CREATE TABLE responses (
    response_id      SERIAL       PRIMARY KEY,
    report_id        VARCHAR(12)  NOT NULL REFERENCES accident_reports (report_id) ON DELETE CASCADE,
    agency           VARCHAR(60)  NOT NULL,
    responder_id     UUID         REFERENCES users (user_id),
    response_status  VARCHAR(15)  NOT NULL DEFAULT 'PENDING',
    notes            TEXT,
    response_time    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at     TIMESTAMPTZ,
    UNIQUE (report_id, agency)                    -- prevents duplicate dispatch to the same agency
);
```

#### Allowed `response_status` Values
1. `PENDING`
2. `ACCEPTED`
3. `RESPONDING`
4. `ON_SCENE`
5. `COMPLETED`
6. `REFERRED`

### `notifications` Table Schema
```sql
CREATE TABLE notifications (
    notification_id  SERIAL       PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES users (user_id) ON DELETE CASCADE,
    title            VARCHAR(120) NOT NULL,
    message          TEXT         NOT NULL,
    type             VARCHAR(15)  NOT NULL DEFAULT 'status_update',   -- status_update | dispatch | broadcast
    related_id       VARCHAR(12)  REFERENCES accident_reports (report_id) ON DELETE SET NULL,
    is_read          BOOLEAN      NOT NULL DEFAULT false,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
```

### `audit_logs` Table Schema
```sql
CREATE TABLE audit_logs (
    audit_log_id  BIGSERIAL    PRIMARY KEY,
    performed_by  UUID         NOT NULL REFERENCES users (user_id),
    action        VARCHAR(40)  NOT NULL,   -- REPORT_VERIFIED | AGENCY_ASSIGNED | USER_DEACTIVATED ...
    target_id     VARCHAR(40),
    details       TEXT,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
```
> The `audit_logs` table is append-only: database triggers block `UPDATE` and `DELETE`.

> The complete SQL script (constraints, indexes, triggers, and sample data) is in `schema.sql` and `seed.sql`.

### REST API Endpoints (Node.js / Express)
| Method | Endpoint | Role Allowed | Purpose |
| :--- | :--- | :--- | :--- |
| POST | `/api/auth/register` | Public | Register a new **Citizen** account (citizen-only) |
| POST | `/api/auth/login` | Public | Citizen login; receive a JWT (rejects responder accounts) |
| POST | `/api/auth/responder/login` | Public | Emergency Responder / Super Admin login; receive a JWT (rejects citizen accounts) |
| POST | `/api/users` | Super Admin | Create an Emergency Responder Head/Member account (role + agency + `responder_rank`) |
| GET | `/api/responder/members` | Respondents, Super Admin | List all `HEAD` and `MEMBER` accounts belonging to the responder's agency |
| POST | `/api/responder/members` | Agency Head (`HEAD`), Super Admin | Create a `MEMBER` or `HEAD` account inside the responder's own agency |
| POST | `/api/responder/assign-member` | Agency Head (`HEAD`), Super Admin | Assign an agency member to any accident report (logs note & notifies member) |
| GET | `/api/users/me` | All roles | View own profile |
| GET / PATCH | `/api/users` , `/api/users/:id` | Super Admin | List, approve, activate, or deactivate users |
| POST | `/api/reports` | Citizen | Submit an accident report (multipart, with photos) |
| GET | `/api/reports/mine` | Citizen | View own report history |
| GET | `/api/reports/public-map` | Citizen | View verified/active incidents and own reports with approximate coordinates and no reporter or medical details |
| GET | `/api/reports` | Super Admin, Respondents | List reports (respondents see only their agency's) |
| PATCH | `/api/reports/:id/verify` | Super Admin, PNP | Verify or reject a report |
| POST | `/api/reports/:id/dispatch` | Super Admin | Assign report to one or more agencies |
| PATCH | `/api/responses/:id` | Assigned respondent | Update response status and notes |
| GET | `/api/notifications` | All roles | List own notifications |
| GET | `/api/audit-logs` | Super Admin | View audit trail |

---

## 16. Image Upload and Storage Flow
Image assets (photographic proof of incidents) are uploaded to the Node.js server using `multipart/form-data` and saved by the **Multer** middleware in server-side storage, while the resulting file paths/URLs are stored in the PostgreSQL `accident_reports.image_urls` column.

```text
Citizen ──> Capture Photo ──> Upload to Node.js API (Multer) ──> Save file in /uploads ──> Generate Image URL ──> Store URL in PostgreSQL (`accident_reports.image_urls`)
```

The mobile report flow also supports repeated live camera photo/video captures. Each item must be reviewed and explicitly added to the report; gallery selection is not offered. Captured items are retained on the reporting device for the citizen's report details. The current backend upload flow remains photo-only and does not make videos or additional local items available to other devices.

---

## 17. Firebase Cloud Messaging (FCM)
FCM is used only as the push-delivery channel. The **Node.js backend** sends notifications to devices through the `firebase-admin` SDK, using the `fcm_token` saved in the `users` table, upon status changes or emergency dispatches. Every notification is also saved in the PostgreSQL `notifications` table.

```text
Citizen Submits Incident
          ↓
  Node.js API Event
          ↓
 Super Admin Alerted
          ↓
  Assigns Incident to Respondent
          ↓
  FCM Push (sent by Node.js)
          ↓
 ┌────────┼──────────┐
 ↓        ↓          ↓
 PNP  Red Cross   Fire Station
          │
          ▼
   Medical Center
```

### System Triggers for Notifications
* New accident report submitted
* Incident assigned to agency
* High-priority emergency broadcast
* Incident status change
* Response complete/resolved confirmation

---

## 18. Google Maps and Location Integration

```text
Report Accident ──> Acquire Device GPS ──> Lat/Lng Coordinates ──> Store in PostgreSQL (via API) ──> Render Pin on Google Maps SDK
```

Authorized personnel and Super Admins can interactively view live incident coordinates, track active cases geographically, and plan optimal route responses.

The responder map uses a distinct agency symbol for each PNP, Red Cross, BFP, and Medical Center station, and applies the signed-in responder's agency symbol to their own location marker.

---

## 19. Android Studio Project Structure

```text
app/
├── java/
│   └── com.valencia.accidentreporting/
│       ├── activities/
│       ├── adapters/
│       ├── models/
│       ├── network/          (Retrofit client, API services, JWT interceptor)
│       ├── notifications/
│       ├── location/
│       ├── maps/
│       └── utils/
├── res/
│   ├── layout/
│   ├── drawable/
│   ├── mipmap/
│   ├── values/
│   └── menu/
└── AndroidManifest.xml
```

### Node.js Backend Project Structure
```text
backend/
├── src/
│   ├── config/         (database pool, environment variables, FCM setup)
│   ├── routes/         (auth, users, reports, responses, notifications, auditLogs)
│   ├── controllers/
│   ├── middleware/     (JWT auth, RBAC role check, Multer upload, rate limiter)
│   ├── services/       (dispatch, notification, location/distance)
│   ├── db/             (schema.sql, seed.sql, query helpers)
│   └── app.js
├── uploads/            (accident photos)
├── .env
└── package.json
```

---

## 20. Main Java Activities List

* **Authentication & Entry:**
  * `SplashActivity.java`
  * `WelcomeActivity.java` (choose Citizen / Resident or Emergency Responder)
  * `LoginActivity.java` (Citizen / Resident login)
  * `RegisterActivity.java` (Citizen / Resident registration only)
  * `ResponderLoginActivity.java` (Emergency Responder and Super Admin login; no registration)

* **Citizen Module:**
  * `CitizenDashboardActivity.java`
  * `ReportAccidentActivity.java`
  * `MyReportsActivity.java`
  * `ReportDetailsActivity.java`

* **PNP Module:**
  * `PNPDashboardActivity.java`
  * `PNPReportsActivity.java`
  * `PNPInvestigationActivity.java`

* **Red Cross Module:**
  * `RedCrossDashboardActivity.java`
  * `RedCrossReportsActivity.java`
  * `RedCrossResponseActivity.java`

* **Fire Station Module:**
  * `FireStationDashboardActivity.java`
  * `FireStationReportsActivity.java`
  * `FireStationResponseActivity.java`

* **Medical Center Module:**
  * `MedicalCenterDashboardActivity.java`
  * `MedicalCasesActivity.java`
  * `MedicalResponseActivity.java`

* **Super Admin Module:**
  * `SuperAdminDashboardActivity.java`
  * `UserManagementActivity.java`
  * `AccidentManagementActivity.java`
  * `RespondentMonitoringActivity.java`
  * `ReportsStatisticsActivity.java`
  * `AuditLogsActivity.java`

* **Shared & Utility Activities:**
  * `ResponderMembersActivity.java` (Agency Head roster creation & report member assignment)
  * `IncidentLocationActivity.java` (Google Maps live tracking & navigation)
  * `SettingsActivity.java` / `EditProfileActivity.java` / `HelpSupportActivity.java`

---

## 21. Final Role Structure Diagram

```text
             MOBILE ACCIDENT REPORTING SYSTEM
                         │
                         ▼
                   WELCOME SCREEN
                         │
          ┌──────────────┴───────────────┐
          ▼                              ▼
  CITIZEN / RESIDENT            EMERGENCY RESPONDER
  Login | Register              Login only (Super Admin creates accounts)
          │                              │
          ▼                              │
  CITIZEN DASHBOARD         ┌────────────┼────────────┬──────────────┐
                            ▼            ▼            ▼              ▼
                           PNP       RED CROSS   FIRE STATION   MEDICAL CENTER
                        DASHBOARD    DASHBOARD    DASHBOARD       DASHBOARD
                            │            │            │              │
                            └────────────┴────────────┴──────────────┘
                                             │
                                             ▼
                                      CASE RESOLUTION

  SUPER ADMIN (signs in via the Responder Login) ──> ADMIN DASHBOARD
```

---

## 22. Final Technology Statement

> **Project Technology Statement**
>
> The **Mobile-Based Accident Reporting System for Valencia City, Bukidnon** will be developed using **Android Studio** with **Pure Java** as the programming language and **XML** for the user interface layout design. The backend will be a **Node.js (Express.js) REST API** that uses **JSON Web Tokens (JWT)** for user registration and login, a **PostgreSQL** relational database for data management, and server-side file storage (**Multer**) for accident images. **Firebase Cloud Messaging** will be used for notifications and emergency alerts, and **Google Maps** with **Android Location Services** will be used for accident location mapping. The app provides a separate login for **Citizens / Residents** and for **Emergency Responders**, and the system will implement role-based access control to provide separate dashboards and functions for the **Citizen**, **Philippine National Police**, **Philippine Red Cross**, **Valencia City Fire Station**, **Valencia Medical Center**, and **Super Admin**.
