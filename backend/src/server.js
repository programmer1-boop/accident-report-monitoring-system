const express = require('express');
const cors = require('cors');
const bcrypt = require('bcryptjs');
const path = require('path');
const fs = require('fs');
require('dotenv').config();

const db = require('./config/db');
const authRouter = require('./routes/auth');
const usersRouter = require('./routes/users');
const incidentRouter = require('./routes/incidents');
const responderRouter = require('./routes/responder');
const adminRouter = require('./routes/admin');
const notificationsRouter = require('./routes/notifications');
const { authenticateToken, requireRole } = require('./middleware/auth');
const { authLimiter, apiLimiter } = require('./middleware/rateLimiter');
const { getIncidentExtraMeta } = require('./services/fcmService');
const fallbackDataStore = require('./services/fallbackDataStore');

const app = express();
const PORT = process.env.PORT || 5000;

const uploadsDir = path.join(__dirname, '..', 'uploads');
if (!fs.existsSync(uploadsDir)) {
  fs.mkdirSync(uploadsDir, { recursive: true });
}

app.use(cors());
app.use(express.json({ limit: '15mb' }));
app.use(express.urlencoded({ extended: true, limit: '15mb' }));

app.get('/uploads/:filename', authenticateToken, async (req, res) => {
  const filename = String(req.params.filename || '');
  if (!/^[A-Za-z0-9._-]+$/.test(filename) || filename === '.' || filename === '..') {
    return res.status(400).json({ error: 'Invalid media filename' });
  }

  const storagePath = `/uploads/${filename}`;
  let mediaRows = [];
  try {
    const result = await db.query(
      `SELECT i.id, i.incident_reference, i.reporter_user_id,
              a.assignment_status, a.assigned_member_id, t.team_type AS assignment_agency
       FROM incident_media m
       JOIN incidents i ON i.id = m.incident_id
       LEFT JOIN incident_assignments a ON a.incident_id = i.id
       LEFT JOIN responder_teams t ON t.id = a.responder_team_id
       WHERE m.storage_path = $1`,
      [storagePath]
    );
    mediaRows = result.rows;
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Media] Media authorization lookup failed:', error.message);
      return res.status(503).json({ error: 'Media access is temporarily unavailable' });
    }
    console.warn('[ARMS Media] PostgreSQL lookup failed; checking development data:', error.message);
  }

  let incident = mediaRows.length > 0 ? mediaRows[0] : null;
  if (!incident && process.env.NODE_ENV !== 'production') {
    incident = fallbackDataStore.listAllIncidents().find((row) => {
      const extra = getIncidentExtraMeta(row.incident_reference);
      return Array.isArray(extra.image_urls) && extra.image_urls.includes(storagePath);
    }) || null;
  }
  if (!incident) return res.status(404).json({ error: 'Media file not found' });

  let authorized = req.user.role === 'SUPER_ADMIN'
    || (req.user.role === 'CITIZEN' && String(incident.reporter_user_id || '') === String(req.user.id));
  if (req.user.role === 'RESPONDER') {
    const extra = getIncidentExtraMeta(incident.incident_reference);
    const assignedAgencies = [
      ...(Array.isArray(extra.assigned_agencies) ? extra.assigned_agencies : []),
      ...(Array.isArray(incident.assigned_agencies) ? incident.assigned_agencies : [])
    ].map((agency) => String(agency).toUpperCase());
    const memberMap = extra.assigned_members_by_agency || {};
    let memberships = [];

    try {
      const membershipResult = await db.query(
        `SELECT t.team_type
         FROM responder_memberships m
         JOIN responder_teams t ON t.id = m.responder_team_id
         WHERE m.responder_profile_id = $1 AND m.is_active = TRUE`,
        [req.user.id]
      );
      memberships = membershipResult.rows;
    } catch (error) {
      if (process.env.NODE_ENV === 'production') {
        console.error('[ARMS Media] Responder membership lookup failed:', error.message);
        return res.status(503).json({ error: 'Media access is temporarily unavailable' });
      }
      const fallbackUser = require('./services/fallbackAuthStore').findById(req.user.id);
      if (fallbackUser) memberships = [{ team_type: fallbackUser.agency_type }];
    }

    authorized = memberships.some((membership) => {
      const agency = String(membership.team_type || '').toUpperCase();
      const assignmentStatus = String(incident.assignment_status || '').toUpperCase();
      const hasTeamAssignment = String(incident.assignment_agency || '').toUpperCase() === agency;
      if (!assignedAgencies.includes(agency) && !hasTeamAssignment) return false;
      if (hasTeamAssignment && !['DISPATCHED', 'ACCEPTED', 'EN_ROUTE', 'ON_SCENE', 'RESOLVED'].includes(assignmentStatus)) {
        return false;
      }

      const callerIsHead = String(req.user.responder_rank || '').toUpperCase() === 'HEAD';
      if (callerIsHead) return true;

      const agencyAssignment = memberMap[agency];
      const hasAnyAgencyMap = Object.keys(memberMap).length > 0;
      const assignedMemberId = (hasTeamAssignment && incident.assigned_member_id)
        ? incident.assigned_member_id
        : (agencyAssignment ? agencyAssignment.id : (!hasAnyAgencyMap ? extra.assigned_member_id : null));
      const assignedMemberEmail = agencyAssignment
        ? agencyAssignment.email
        : (!hasAnyAgencyMap ? extra.assigned_member_email : null);

      if (assignedMemberId && String(assignedMemberId) === String(req.user.id)) return true;
      if (assignedMemberEmail && req.user.email
          && String(assignedMemberEmail).trim().toLowerCase() === String(req.user.email).trim().toLowerCase()) {
        return true;
      }
      return false;
    });
  }

  if (!authorized) return res.status(403).json({ error: 'You are not authorized to view this media file' });

  const filePath = path.join(uploadsDir, filename);
  if (!fs.existsSync(filePath)) return res.status(404).json({ error: 'Media file not found' });
  res.setHeader('Cache-Control', 'private, no-store');
  return res.sendFile(filePath, (error) => {
    if (error && !res.headersSent) {
      res.status(error.statusCode || 404).json({ error: 'Media file could not be served' });
    }
  });
});

// Rate Limiting & API Routers (aligned with Section 15 & Section 19)
app.use('/api/auth', authLimiter, authRouter);
app.use('/api', apiLimiter);
app.use('/api/users', usersRouter);
app.use('/api/incidents', incidentRouter);
app.use('/api/reports', incidentRouter);
app.use('/api/responder', responderRouter);
app.use('/api/responses', responderRouter);
app.use('/api/notifications', notificationsRouter);
app.use('/api/admin', adminRouter);

// Spec alias: GET /api/audit-logs -> Super Admin audit trail (Section 15)
app.get('/api/audit-logs', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const page = parseInt(req.query.page || '1', 10);
  const limit = Math.min(parseInt(req.query.limit || '20', 10), 100);
  const offset = (Math.max(page, 1) - 1) * limit;

  try {
    const countResult = await db.query('SELECT COUNT(*) FROM audit_logs');
    const totalLogs = parseInt(countResult.rows[0].count, 10);
    const logsResult = await db.query(
      `SELECT a.id, a.action, a.entity_type, a.entity_id, a.metadata, a.created_at,
              p.full_name AS actor_name, p.role AS actor_role
       FROM audit_logs a
       LEFT JOIN profiles p ON a.actor_profile_id = p.id
       ORDER BY a.created_at DESC
       LIMIT $1 OFFSET $2`,
      [limit, offset]
    );
    res.json({ page, limit, total: totalLogs, logs: logsResult.rows });
  } catch (err) {
    const fallbackDataStore = require('./services/fallbackDataStore');
    const fb = fallbackDataStore.listAuditLogs(page, limit);
    res.json({ page, limit, total: fb.total, logs: fb.logs });
  }
});

// Protected Current User Route
app.get('/api/auth/me', authenticateToken, (req, res) => {
  res.json({
    status: 'AUTHENTICATED',
    user: req.user
  });
});

// Privileged Admin Check Route
app.get('/api/auth/admin-only', authenticateToken, requireRole('SUPER_ADMIN'), (req, res) => {
  res.json({
    status: 'AUTHORIZED',
    message: 'Welcome Super Admin',
    user: req.user
  });
});

// Health Check Endpoint
app.get('/api/health', async (req, res) => {
  let dbStatus = 'NOT_CONNECTED';
  try {
    await db.query('SELECT 1');
    dbStatus = 'CONNECTED';
  } catch (err) {
    dbStatus = 'UNAVAILABLE (Check .env credentials)';
  }

  res.json({
    status: 'ONLINE',
    system: 'Mobile-Based Accident Reporting System for Valencia City, Bukidnon',
    service_area: 'Valencia City, Bukidnon, Philippines',
    database: dbStatus,
    timestamp: new Date().toISOString()
  });
});

async function seedDefaultUsers() {
  if (process.env.NODE_ENV === 'production') {
    console.log('[ARMS Seed] Skipping development accounts in production.');
    return;
  }

  try {
    // Ensure all 4 required Valencia City emergency agencies exist in responder_teams table
    const teams = [
      { name: 'Philippine National Police (PNP) Valencia Station', type: 'PNP' },
      { name: 'Philippine Red Cross - Bukidnon Chapter', type: 'RED_CROSS' },
      { name: 'Valencia City Fire Station (BFP)', type: 'BFP' },
      { name: 'Valencia Medical Center', type: 'MEDICAL_EMS' }
    ];

    const teamIds = {};
    for (const t of teams) {
      const teamRes = await db.query('SELECT id FROM responder_teams WHERE team_type = $1 LIMIT 1', [t.type]);
      if (teamRes.rows.length === 0) {
        const insRes = await db.query(
          `INSERT INTO responder_teams (team_name, team_type, is_active)
           VALUES ($1, $2, TRUE)
           ON CONFLICT (team_name) DO UPDATE SET is_active = TRUE
           RETURNING id`,
          [t.name, t.type]
        );
        teamIds[t.type] = insRes.rows[0].id;
      } else {
        teamIds[t.type] = teamRes.rows[0].id;
        await db.query('UPDATE responder_teams SET is_active = TRUE WHERE id = $1', [teamIds[t.type]]);
      }
    }

    // Default accounts for all 6 required account types (Citizen, 4 Agency Head + Member pairs, Super Admin)
    const defaultAccounts = [
      { name: 'Juan Citizen', email: 'citizen@arms.gov.ph', role: 'CITIZEN', agency: null, rank: null },
      { name: 'PNP Station Head Commander', email: 'pnp@arms.gov.ph', role: 'RESPONDER', agency: 'PNP', rank: 'HEAD' },
      { name: 'Patrolman Marco Reyes (PNP)', email: 'pnp.member@arms.gov.ph', role: 'RESPONDER', agency: 'PNP', rank: 'MEMBER' },
      { name: 'Red Cross Chapter Head', email: 'redcross@arms.gov.ph', role: 'RESPONDER', agency: 'RED_CROSS', rank: 'HEAD' },
      { name: 'EMT Sofia Cruz (Red Cross)', email: 'redcross.member@arms.gov.ph', role: 'RESPONDER', agency: 'RED_CROSS', rank: 'MEMBER' },
      { name: 'Valencia Fire Marshal (Head)', email: 'fire@arms.gov.ph', role: 'RESPONDER', agency: 'BFP', rank: 'HEAD' },
      { name: 'FO1 Carlo Mendoza (Fire Station)', email: 'fire.member@arms.gov.ph', role: 'RESPONDER', agency: 'BFP', rank: 'MEMBER' },
      { name: 'Medical Center ER Head', email: 'medical@arms.gov.ph', role: 'RESPONDER', agency: 'MEDICAL_EMS', rank: 'HEAD' },
      { name: 'Dr. Elena Santos (ER Member)', email: 'medical.member@arms.gov.ph', role: 'RESPONDER', agency: 'MEDICAL_EMS', rank: 'MEMBER' },
      { name: 'System Super Admin', email: 'admin@arms.gov.ph', role: 'SUPER_ADMIN', agency: null, rank: null }
    ];

    const passwordHash = await bcrypt.hash('password123', 12);

    for (const acc of defaultAccounts) {
      const existing = await db.query('SELECT id, responder_rank FROM profiles WHERE LOWER(email) = LOWER($1)', [acc.email]);
      let userId;
      if (existing.rows.length === 0) {
        const pRes = await db.query(
          `INSERT INTO profiles (full_name, email, role, responder_rank, account_status) VALUES ($1, $2, $3, $4, 'ACTIVE') RETURNING id`,
          [acc.name, acc.email, acc.role, acc.rank]
        );
        userId = pRes.rows[0].id;
        await db.query(
          `INSERT INTO user_credentials (user_id, password_hash) VALUES ($1, $2) ON CONFLICT (user_id) DO NOTHING`,
          [userId, passwordHash]
        );
        console.log(`[ARMS Seed] Created account: ${acc.email} (${acc.role} - ${acc.agency || 'N/A'})`);
      } else {
        userId = existing.rows[0].id;
        if (acc.rank && !existing.rows[0].responder_rank) {
          await db.query('UPDATE profiles SET responder_rank = $1 WHERE id = $2', [acc.rank, userId]);
        }
      }

      if (acc.role === 'RESPONDER' && acc.agency && teamIds[acc.agency]) {
        await db.query(
          `INSERT INTO responder_memberships (responder_profile_id, responder_team_id, is_active)
           VALUES ($1, $2, TRUE)
           ON CONFLICT DO NOTHING`,
          [userId, teamIds[acc.agency]]
        );
      }
    }

    console.log('[ARMS Seed] All 6 required roles & emergency agencies verified.');
  } catch (seedErr) {
    console.error('[ARMS Seed] Notice during seeding:', seedErr.message);
  }
}

app.listen(PORT, '0.0.0.0', () => {
  console.log(`[ARMS Backend] Server running on port ${PORT}`);
  seedDefaultUsers();
});
