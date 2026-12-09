const express = require('express');
const bcrypt = require('bcryptjs');
const db = require('../config/db');
const { authenticateToken, requireRole, inferResponderRank } = require('../middleware/auth');
const { getIncidentExtraMeta, getUserExtraMeta } = require('../services/fcmService');
const fallbackAuthStore = require('../services/fallbackAuthStore');
const fallbackDataStore = require('../services/fallbackDataStore');

const router = express.Router();

const ALLOWED_STAFF_ROLES = ['RESPONDER'];
const ALLOWED_ACCOUNT_STATUSES = ['ACTIVE', 'SUSPENDED', 'DEACTIVATED'];
const ALLOWED_TEAM_TYPES = ['PNP', 'RED_CROSS', 'BFP', 'MEDICAL_EMS'];

function buildIncidentsAnalyticsResponse(rawRows) {
  const byBarangay = {};
  const byType = {};
  let pendingCount = 0;
  let activeCount = 0;
  let resolvedCount = 0;
  let dailyCount = 0;
  let weeklyCount = 0;
  let monthlyCount = 0;
  let yearlyCount = 0;

  const nowMs = Date.now();
  const dayMs = 24 * 60 * 60 * 1000;

  const enrichedRows = rawRows.map((row) => {
    const extra = getIncidentExtraMeta(row.incident_reference);
    const barangay = extra.barangay || (row.landmark_address || 'Barangay Poblacion').split(',')[0].trim() || 'Barangay Poblacion';
    byBarangay[barangay] = (byBarangay[barangay] || 0) + 1;

    const t = row.incident_type || 'ROAD_ACCIDENT';
    byType[t] = (byType[t] || 0) + 1;

    const st = String(row.current_status || '').toUpperCase();
    if (['SUBMITTED', 'UNDER_REVIEW', 'PENDING'].includes(st)) pendingCount++;
    else if (st === 'RESOLVED') resolvedCount++;
    else if (!['REJECTED', 'CANCELLED'].includes(st)) activeCount++;

    const createdMs = row.created_at ? new Date(row.created_at).getTime() : nowMs;
    const ageMs = Math.max(0, nowMs - createdMs);
    if (ageMs <= dayMs) dailyCount++;
    if (ageMs <= 7 * dayMs) weeklyCount++;
    if (ageMs <= 30 * dayMs) monthlyCount++;
    if (ageMs <= 365 * dayMs) yearlyCount++;

    return {
      ...row,
      barangay,
      number_of_vehicles: extra.number_of_vehicles ?? 1,
      number_of_people: extra.number_of_people ?? 1,
      number_of_injured: extra.number_of_injured ?? 0,
      image_urls: extra.image_urls || [],
      assigned_agencies: extra.assigned_agencies || row.assigned_agencies || []
    };
  });

  return {
    total: enrichedRows.length,
    pending: pendingCount,
    active: activeCount,
    resolved: resolvedCount,
    incidents: enrichedRows,
    analytics: {
      by_barangay: byBarangay,
      by_type: byType,
      by_period: {
        daily: dailyCount,
        weekly: weeklyCount,
        monthly: monthlyCount,
        yearly: yearlyCount
      }
    }
  };
}

router.post('/provision-staff', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const { full_name, email, phone_number, role, password, responder_team_id, agency } = req.body;

  if (!full_name || !full_name.trim()) return res.status(400).json({ error: 'Full name is required' });
  if (!email || !email.trim() || !email.includes('@')) return res.status(400).json({ error: 'Valid email address is required' });
  if (!password || password.length < 6) return res.status(400).json({ error: 'Password must be at least 6 characters long' });

  const normalizedRole = role ? role.toUpperCase().trim() : '';
  if (!ALLOWED_STAFF_ROLES.includes(normalizedRole)) {
    return res.status(400).json({ error: `Invalid staff role. Allowed: ${ALLOWED_STAFF_ROLES.join(', ')}` });
  }

  const normalizedEmail = email.trim().toLowerCase();
  const normalizedPhone = phone_number ? phone_number.trim() : null;
  const adminActorId = req.user.id;
  const passwordHash = await bcrypt.hash(password, 12);

  let client;
  try {
    client = await db.pool.connect();
    await client.query('BEGIN');

    const existing = await client.query('SELECT id FROM profiles WHERE LOWER(email) = LOWER($1)', [normalizedEmail]);
    if (existing.rows.length > 0) {
      await client.query('ROLLBACK');
      return res.status(409).json({ error: 'An account with this email address already exists.' });
    }

    const profileResult = await client.query(
      `INSERT INTO profiles (full_name, email, phone_number, role, account_status)
       VALUES ($1, $2, $3, $4, 'ACTIVE')
       RETURNING id, full_name, email, phone_number, role, account_status, created_at`,
      [full_name.trim(), normalizedEmail, normalizedPhone, normalizedRole]
    );
    const newStaff = profileResult.rows[0];

    await client.query(`INSERT INTO user_credentials (user_id, password_hash) VALUES ($1, $2)`, [newStaff.id, passwordHash]);

    if (normalizedRole === 'RESPONDER' && responder_team_id) {
      const teamCheck = await client.query('SELECT id FROM responder_teams WHERE id = $1', [responder_team_id]);
      if (teamCheck.rows.length > 0) {
        await client.query(
          `INSERT INTO responder_memberships (responder_profile_id, responder_team_id, is_active) VALUES ($1, $2, TRUE)`,
          [newStaff.id, responder_team_id]
        );
      }
    }

    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, 'PROVISION_STAFF_ACCOUNT', 'PROFILE', $2, $3)`,
      [adminActorId, newStaff.id, JSON.stringify({ role: normalizedRole, email: normalizedEmail, responder_team_id })]
    );

    await client.query('COMMIT');
    return res.status(201).json({ message: `Staff account successfully provisioned as ${normalizedRole}`, staff: newStaff });
  } catch (_) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    if (fallbackAuthStore.findByLogin(normalizedEmail)) {
      return res.status(409).json({ error: 'An account with this email address already exists.' });
    }
    const created = fallbackAuthStore.createUser({
      full_name: full_name.trim(),
      email: normalizedEmail,
      phone_number: normalizedPhone,
      role: normalizedRole,
      agency_type: agency || normalizedRole,
      agency: full_name.trim(),
      password_hash: passwordHash
    });
    fallbackDataStore.addAuditLog({
      actor_profile_id: adminActorId,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: 'PROVISION_STAFF_ACCOUNT',
      entity_type: 'PROFILE',
      entity_id: created.id,
      metadata: { role: normalizedRole, email: normalizedEmail }
    });
    const { password_hash: _ph, ...safe } = created;
    return res.status(201).json({ message: `Staff account successfully provisioned as ${normalizedRole}`, staff: safe });
  } finally {
    if (client) client.release();
  }
});

router.post('/account-status', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const { profile_id, account_status } = req.body;
  if (!profile_id || !account_status) return res.status(400).json({ error: 'profile_id and account_status are required' });

  const normalizedStatus = account_status.toUpperCase().trim();
  if (!ALLOWED_ACCOUNT_STATUSES.includes(normalizedStatus)) {
    return res.status(400).json({ error: `Invalid account_status. Must be one of: ${ALLOWED_ACCOUNT_STATUSES.join(', ')}` });
  }
  const adminActorId = req.user.id;
  if (profile_id === adminActorId) {
    return res.status(400).json({ error: 'You cannot suspend or deactivate your own Super Admin account' });
  }

  let client;
  try {
    client = await db.pool.connect();
    await client.query('BEGIN');

    const targetCheck = await client.query(`SELECT id, role, account_status FROM profiles WHERE id = $1 FOR UPDATE`, [profile_id]);
    if (targetCheck.rows.length === 0) {
      await client.query('ROLLBACK');
      return res.status(404).json({ error: 'User profile not found' });
    }
    const targetUser = targetCheck.rows[0];

    if (targetUser.role === 'SUPER_ADMIN' && normalizedStatus !== 'ACTIVE') {
      const activeAdminCount = await client.query(
        `SELECT COUNT(*) FROM profiles WHERE role = 'SUPER_ADMIN' AND account_status = 'ACTIVE' AND id != $1`,
        [profile_id]
      );
      if (parseInt(activeAdminCount.rows[0].count, 10) === 0) {
        await client.query('ROLLBACK');
        return res.status(400).json({ error: 'Cannot deactivate or suspend the last remaining active Super Admin account' });
      }
    }

    await client.query(`UPDATE profiles SET account_status = $1 WHERE id = $2`, [normalizedStatus, profile_id]);
    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, 'UPDATE_ACCOUNT_STATUS', 'PROFILE', $2, $3)`,
      [adminActorId, profile_id, JSON.stringify({ previousStatus: targetUser.account_status, newStatus: normalizedStatus })]
    );
    await client.query('COMMIT');
    return res.json({ message: `Account status updated to ${normalizedStatus}`, profile_id, account_status: normalizedStatus });
  } catch (_) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    const updated = fallbackAuthStore.updateStatus(profile_id, normalizedStatus);
    if (!updated) return res.status(404).json({ error: 'User profile not found' });
    fallbackDataStore.addAuditLog({
      actor_profile_id: adminActorId,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: 'UPDATE_ACCOUNT_STATUS',
      entity_type: 'PROFILE',
      entity_id: profile_id,
      metadata: { newStatus: normalizedStatus }
    });
    return res.json({ message: `Account status updated to ${normalizedStatus}`, profile_id, account_status: normalizedStatus });
  } finally {
    if (client) client.release();
  }
});

router.post('/teams', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const { team_name, team_type, description, is_active } = req.body;
  if (!team_name || !team_name.trim()) return res.status(400).json({ error: 'team_name is required' });

  const normalizedType = team_type ? team_type.toUpperCase().trim() : 'OTHER';
  if (!ALLOWED_TEAM_TYPES.includes(normalizedType)) {
    return res.status(400).json({ error: `Invalid team_type. Must be one of: ${ALLOWED_TEAM_TYPES.join(', ')}` });
  }
  const activeState = typeof is_active === 'boolean' ? is_active : false;

  let client;
  try {
    client = await db.pool.connect();
    await client.query('BEGIN');
    const result = await client.query(
      `INSERT INTO responder_teams (team_name, team_type, description, is_active)
       VALUES ($1, $2, $3, $4)
       ON CONFLICT (team_name) DO UPDATE SET team_type = EXCLUDED.team_type, description = EXCLUDED.description, is_active = EXCLUDED.is_active
       RETURNING id, team_name, team_type, description, is_active, created_at`,
      [team_name.trim(), normalizedType, description ? description.trim() : null, activeState]
    );
    const team = result.rows[0];
    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, 'MANAGE_RESPONDER_TEAM', 'RESPONDER_TEAM', $2, $3)`,
      [req.user.id, team.id, JSON.stringify({ team_name: team.team_name, is_active: team.is_active })]
    );
    await client.query('COMMIT');
    return res.json({ message: 'Responder team created or updated successfully', team });
  } catch (_) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    const team = fallbackDataStore.upsertTeam({ team_name: team_name.trim(), team_type: normalizedType, description, is_active: activeState });
    return res.json({ message: 'Responder team created or updated successfully', team });
  } finally {
    if (client) client.release();
  }
});

router.get('/users', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    const usersResult = await db.query(
      `SELECT p.id, p.full_name AS name, p.full_name, p.email, p.phone_number, p.role, p.responder_rank,
              p.account_status AS status, p.account_status, p.created_at,
              t.team_name AS agency, t.team_type AS agency_type
       FROM profiles p
       LEFT JOIN responder_memberships rm ON rm.responder_profile_id = p.id AND rm.is_active = TRUE
       LEFT JOIN responder_teams t ON rm.responder_team_id = t.id
       ORDER BY p.created_at DESC`
    );
    const enriched = usersResult.rows.map((u) => {
      const extra = getUserExtraMeta(u.id);
      return {
        ...u,
        responder_rank: u.role === 'RESPONDER' ? inferResponderRank(u, extra) : null
      };
    });
    return res.json({ users: enriched });
  } catch (_) {
    const mapped = fallbackAuthStore.listAllPublic().map((u) => ({
      id: u.id,
      name: u.full_name,
      full_name: u.full_name,
      email: u.email,
      phone_number: u.phone_number,
      role: u.role,
      responder_rank: u.responder_rank || null,
      agency: u.agency || null,
      agency_type: u.agency_type || null,
      status: u.account_status,
      account_status: u.account_status,
      created_at: u.created_at
    }));
    return res.json({ users: mapped });
  }
});

router.get('/audit-logs', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const page = parseInt(req.query.page || '1', 10);
  const limit = Math.min(parseInt(req.query.limit || '20', 10), 100);
  const offset = (Math.max(page, 1) - 1) * limit;

  try {
    const countResult = await db.query('SELECT COUNT(*) FROM audit_logs');
    const totalLogs = parseInt(countResult.rows[0].count, 10);
    const logsResult = await db.query(
      `SELECT a.id, a.action, a.entity_type, a.entity_id, a.metadata, a.created_at, p.full_name AS actor_name, p.role AS actor_role
       FROM audit_logs a LEFT JOIN profiles p ON a.actor_profile_id = p.id
       ORDER BY a.created_at DESC LIMIT $1 OFFSET $2`,
      [limit, offset]
    );
    return res.json({ page, limit, total: totalLogs, logs: logsResult.rows });
  } catch (_) {
    const fb = fallbackDataStore.listAuditLogs(page, limit);
    return res.json({ page, limit, total: fb.total, logs: fb.logs });
  }
});

router.get('/incidents', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    const result = await db.query(
      `SELECT id, incident_reference, incident_type, description, latitude, longitude,
              landmark_address, current_status, submitted_at, created_at
       FROM incidents ORDER BY created_at DESC LIMIT 100`
    );
    return res.json(buildIncidentsAnalyticsResponse(result.rows));
  } catch (_) {
    return res.json(buildIncidentsAnalyticsResponse(fallbackDataStore.listAllIncidents()));
  }
});

module.exports = router;
