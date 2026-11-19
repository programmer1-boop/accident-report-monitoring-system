# ARMS Backend & PostgreSQL Setup Guide

Follow these steps to run your Node.js backend server and connect your Android application to your PostgreSQL database so that all submitted emergency reports are permanently saved in the cloud and never disappear upon uninstallation.

---

## Step 1: Open Terminal in the Backend Folder
Open your terminal (Command Prompt, PowerShell, or VS Code terminal) and navigate to the `backend` folder inside your project directory:

```bash
cd backend
```

---

## Step 2: Configure Your `.env` File
Ensure your `.env` file inside the `backend/` folder contains your correct PostgreSQL database connection string and server configuration:

```env
PORT=5000
DATABASE_URL=postgres://username:password@localhost:5432/arms_database
JWT_SECRET=your_secure_jwt_secret_here
```

---

## Step 3: Install Dependencies & Run Database Migrations
If you haven't installed dependencies yet, run:

```bash
npm install
```

Then run any pending database migrations to create the required tables (`incidents`, `users`, `responder_teams`, `incident_assignments`, etc.):

```bash
npm run migrate
```

---

## Step 4: Start the Backend Server
Start your Node.js Express server:

```bash
npm start
```
*(You should see a message in the console indicating that the server is running on port 5000 and connected to PostgreSQL).*

---

## Step 5: Test Report Persistence
1. Run your Android app on the Emulator (which automatically connects to `http://10.0.2.2:5000/api`).
2. Submit an emergency report.
3. Check your PostgreSQL database (via pgAdmin or psql) to verify the incident row was successfully inserted.
4. Uninstall the app from your phone/emulator, reinstall it, sign in, and open your reports history—**your reports will automatically pull from your PostgreSQL database and reappear instantly!**
