const express = require('express');
const bcrypt = require('bcryptjs');
const db = require('../config/db');
const { authenticateToken, requireRole, inferResponderRank } = require('../middleware/auth');
const {
  getIncidentExtraMeta,
  setIncidentExtraMeta,
  getUserExtraMeta,
  setUserExtraMeta,
  appendIncidentNote,
  notify
} = require('../services/fcmService');
const fallbackAuthStore = require('../services/fallbackAuthStore');
const fallbackDataStore = require('../services/fallbackDataStore');

const router = express.Router();

const ALLOWED_RESPONDER_STATUSES = [
  'PENDING',
  'ACCEPTED',
  'DECLINED',
  'RESPONDING',
  'EN_ROUTE',
  'ON_SCENE',
  'COMPLETED',
  'RESOLVED',
  'REFERRED'
];
const ACTIVE_ASSIGNMENT_STATUSES = new Set(['DISPATCHED', 'ACCEPTED', 'EN_ROUTE', 'ON_SCENE']);
const TERMINAL_INCIDENT_STATUSES = new Set(['RESOLVED', 'REJECTED', 'CANCELLED']);

function extractAgencyAssignedMember(row, callerAgencyType) {
  const extra = getIncidentExtraMeta(row.incident_reference);
  const membersMap = extra.assigned_members_by_agency || row.assigned_members_by_agency || {};
  const agencyKey = callerAgencyType ? String(callerAgencyType).toUpperCase() : null;
  const agencyAssigned = (agencyKey && membersMap[agencyKey]) ? membersMap[agencyKey] : null;
  const hasAnyAgencyMap = Object.keys(membersMap).length > 0;

  const id = row.db_assigned_member_id
    || (agencyAssigned ? agencyAssigned.id : null)
    || (!hasAnyAgencyMap ? (extra.assigned_member_id || row.assigned_member_id || null) : null);
  const name = row.db_assigned_member_name
    || (agencyAssigned ? agencyAssigned.name : null)
    || (!hasAnyAgencyMap ? (extra.assigned_member_name || row.assigned_member_name || null) : null);
  const email = row.db_assigned_member_email
    || (agencyAssigned ? agencyAssigned.email : null)
    || (!hasAnyAgencyMap ? (extra.assigned_member_email || row.assigned_member_email || null) : null);

  return { id, name, email, membersMap, extra };
}

function isAssignedToResponderMember(row, user, callerAgencyType) {
  if (!row || !user) return false;
  const { id, email, name } = extractAgencyAssignedMember(row, callerAgencyType);
  if (!id && !email && !name) return false;
  if (id && user.id && String(id) === String(user.id)) return true;
  if (email && user.email && String(email).trim().toLowerCase() === String(user.email).trim().toLowerCase()) return true;
  if (!id && !email && name && user.full_name
      && String(name).trim().toLowerCase() === String(user.full_name).trim().toLowerCase()) {
    return true;
  }
  return false;
}

function enrichDispatchRow(row, callerAgencyType) {
  const { id: assignedMemberId, name: assignedMemberName, email: assignedMemberEmail, membersMap, extra } =
    extractAgencyAssignedMember(row, callerAgencyType);
  const dbMediaUrls = Array.isArray(row.db_image_urls) ? row.db_image_urls.filter(Boolean) : [];
  const extraUrls = Array.isArray(extra.image_urls) ? extra.image_urls.filter(Boolean) : [];
  const mergedImageUrls = Array.from(new Set([...extraUrls, ...dbMediaUrls]));
  return {
    ...row,
    incident_id: row.incident_id || row.id,
    barangay: extra.barangay || (row.landmark_address ? String(row.landmark_address).split(',')[0].trim() : 'Poblacion'),
    number_of_vehicles: extra.number_of_vehicles ?? 1,
    number_of_people: extra.number_of_people ?? 1,
    number_of_injured: extra.number_of_injured ?? 0,
    image_urls: mergedImageUrls,
    assigned_agencies: Array.isArray(extra.assigned_agencies) && extra.assigned_agencies.length > 0
      ? extra.assigned_agencies
      : (Array.isArray(row.assigned_agencies) ? row.assigned_agencies : []),
    assigned_members_by_agency: membersMap,
    assigned_member_id: assignedMemberId,
    assigned_member_name: assignedMemberName,
    assigned_member_email: assignedMemberEmail,
    referred_to: extra.referred_to || null,
    referred_from: extra.referred_from || null,
    notes: Array.isArray(extra.notes) ? extra.notes : []
  };
}

router.get('/dispatches', authenticateToken, requireRole('RESPONDER'), async (req, res) => {
  const responderId = req.user.id;
  const includeHistory = req.query.include_history === 'true';

  try {
    const membershipResult = await db.query(
      `SELECT m.responder_team_id, t.team_name, t.team_type AS agency_type
       FROM responder_memberships m
       JOIN responder_teams t ON m.responder_team_id = t.id
       WHERE m.responder_profile_id = $1 AND m.is_active = TRUE`,
      [responderId]
    );

    if (membershipResult.rows.length === 0) {
      return res.json({
        message: 'No active office/team membership assigned to your profile',
        team_name: 'Valencia Emergency Operations Center',
        agency_type: req.user.agency_type || 'RED_CROSS',
        dispatches: []
      });
    }

    const team = membershipResult.rows[0];
    const teamId = team.responder_team_id;
    const agencyType = String(team.agency_type || '').toUpperCase();

    const dispatchesResult = await db.query(
      `SELECT a.id AS assignment_id, a.assignment_status, a.assigned_at, a.accepted_at, a.en_route_at, a.on_scene_at, a.completed_at,
              a.assigned_member_id AS db_assigned_member_id,
              pm.full_name AS db_assigned_member_name, pm.email AS db_assigned_member_email,
              i.id AS incident_id, i.incident_reference, i.incident_type, i.description, i.latitude, i.longitude,
              i.landmark_address, i.current_status, i.created_at,
              p.full_name AS reporter_name, p.phone_number AS reporter_phone,
              COALESCE((SELECT array_agg(m.storage_path) FROM incident_media m WHERE m.incident_id = i.id), '{}') AS db_image_urls
       FROM incidents i
       LEFT JOIN incident_assignments a ON a.incident_id = i.id AND a.responder_team_id = $1
       LEFT JOIN profiles pm ON a.assigned_member_id = pm.id
       LEFT JOIN profiles p ON i.reporter_user_id = p.id
       ORDER BY i.created_at DESC
       LIMIT 100`,
      [teamId]
    );

    const callerIsHead = isHeadOrSuperAdmin(req.user);
    const visible = dispatchesResult.rows
      .map((r) => enrichDispatchRow(r, agencyType))
      .filter((row) => {
        const belongs = Boolean(row.assignment_id)
          || (Array.isArray(row.assigned_agencies) && row.assigned_agencies.includes(agencyType))
          || (agencyType === 'MEDICAL_EMS' && row.referred_to === 'MEDICAL_CENTER');
        if (!belongs) return false;
        if (!callerIsHead && !isAssignedToResponderMember(row, req.user, agencyType)) return false;
        if (!includeHistory && ['RESOLVED', 'REJECTED', 'CANCELLED'].includes(String(row.current_status).toUpperCase())) return false;
        return true;
      });

    return res.json({
      team_id: teamId,
      team_name: team.team_name,
      agency_type: team.agency_type,
      responder_rank: req.user.responder_rank || 'HEAD',
      dispatches: visible
    });
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Responder] Dispatch lookup failed:', error.message);
      return res.status(503).json({ error: 'Responder dispatches are temporarily unavailable' });
    }
    const agencyType = String(req.user.agency_type || 'RED_CROSS').toUpperCase();
    const callerIsHead = isHeadOrSuperAdmin(req.user);
    const visible = fallbackDataStore.listAllIncidents()
      .map((r) => enrichDispatchRow(r, agencyType))
      .filter((row) => {
        const belongs = (Array.isArray(row.assigned_agencies) && row.assigned_agencies.includes(agencyType))
          || (agencyType === 'MEDICAL_EMS' && row.referred_to === 'MEDICAL_CENTER');
        if (!belongs) return false;
        if (!callerIsHead && !isAssignedToResponderMember(row, req.user, agencyType)) return false;
        if (!includeHistory && ['RESOLVED', 'REJECTED', 'CANCELLED'].includes(String(row.current_status).toUpperCase())) return false;
        return true;
      });

    return res.json({
      team_name: req.user.agency || agencyType,
      agency_type: agencyType,
      responder_rank: req.user.responder_rank || 'HEAD',
      dispatches: visible
    });
  }
});

async function resolveCallerAgency(user) {
  let agencyType = String(user.agency_type || '').toUpperCase().trim();
  let agencyName = user.agency || null;
  let teamId = null;

  try {
    const m = await db.query(
      `SELECT m.responder_team_id, t.team_type, t.team_name
       FROM responder_memberships m
       JOIN responder_teams t ON m.responder_team_id = t.id
       WHERE m.responder_profile_id = $1 AND m.is_active = TRUE
       LIMIT 1`,
      [user.id]
    );
    if (m.rows.length > 0) {
      teamId = m.rows[0].responder_team_id;
      agencyType = String(m.rows[0].team_type || '').toUpperCase();
      agencyName = m.rows[0].team_name;
    }
  } catch (error) {
    if (process.env.NODE_ENV === 'production') throw error;
  }

  if (!agencyType || agencyType === 'RESPONDER' || agencyType === 'SUPER_ADMIN') {
    agencyType = process.env.NODE_ENV === 'production' ? null : 'PNP';
  }
  if (!agencyName) {
    const defaults = {
      PNP: 'Philippine National Police (PNP) Valencia Station',
      RED_CROSS: 'Philippine Red Cross - Bukidnon Chapter',
      BFP: 'Valencia City Fire Station (BFP)',
      MEDICAL_EMS: 'Valencia Medical Center'
    };
    agencyName = defaults[agencyType] || (agencyType ? 'Valencia Emergency Agency' : null);
  }
  return { agencyType, agencyName, teamId };
}

async function resolveAgencyForRequest(req, res) {
  try {
    const agency = await resolveCallerAgency(req.user);
    if (req.user.role === 'RESPONDER' && !agency.teamId) {
      const fallbackUser = process.env.NODE_ENV === 'production'
        ? null
        : fallbackAuthStore.findById(req.user.id);
      if (!fallbackUser || String(fallbackUser.agency_type || '').toUpperCase() !== String(agency.agencyType || '').toUpperCase()) {
        res.status(403).json({ error: 'An active responder team membership is required' });
        return null;
      }
    }
    return agency;
  } catch (error) {
    console.error('[ARMS Responder] Team membership lookup failed:', error.message);
    res.status(503).json({ error: 'Responder team membership is temporarily unavailable' });
    return null;
  }
}

function isHeadOrSuperAdmin(user) {
  if (!user) return false;
  if (user.role === 'SUPER_ADMIN') return true;
  return user.role === 'RESPONDER' && String(user.responder_rank || '').toUpperCase() === 'HEAD';
}

function canAccessIncidentForAgency(user, agencyType, incident, assignmentMemberId) {
  if (!user || user.role === 'SUPER_ADMIN') return true;

  const incidentStatus = String(incident.incident_current_status || incident.current_status || '').toUpperCase();
  const assignmentStatus = String(incident.assignment_status || '').toUpperCase();
  if (TERMINAL_INCIDENT_STATUSES.has(incidentStatus)
    || (assignmentStatus && !ACTIVE_ASSIGNMENT_STATUSES.has(assignmentStatus))) {
    return false;
  }

  const agency = String(agencyType || '').toUpperCase();
  const extra = getIncidentExtraMeta(incident.incident_reference);
  const assignedAgencies = [
    ...(Array.isArray(incident.assigned_agencies) ? incident.assigned_agencies : []),
    ...(Array.isArray(extra.assigned_agencies) ? extra.assigned_agencies : [])
  ].map((value) => String(value).toUpperCase());
  const hasTeamAssignment = Boolean(incident.assignment_id) && !Array.isArray(incident.assigned_agencies);
  const hasAssignment = hasTeamAssignment || assignedAgencies.includes(agency);
  if (!hasAssignment) return false;

  const rowWithDbMember = assignmentMemberId
    ? { ...incident, db_assigned_member_id: assignmentMemberId }
    : incident;
  if (!isHeadOrSuperAdmin(user) && !isAssignedToResponderMember(rowWithDbMember, user, agency)) {
    return false;
  }
  return true;
}

function isIncidentAssignedToAgency(incident, agencyType) {
  const incidentStatus = String(incident.current_status || '').toUpperCase();
  const assignmentStatus = String(incident.assignment_status || '').toUpperCase();
  if (TERMINAL_INCIDENT_STATUSES.has(incidentStatus)) return false;
  if (assignmentStatus && !ACTIVE_ASSIGNMENT_STATUSES.has(assignmentStatus)) return false;

  const agency = String(agencyType || '').toUpperCase();
  const extra = getIncidentExtraMeta(incident.incident_reference);
  const assignedAgencies = [
    ...(Array.isArray(incident.assigned_agencies) ? incident.assigned_agencies : []),
    ...(Array.isArray(extra.assigned_agencies) ? extra.assigned_agencies : [])
  ].map((value) => String(value).toUpperCase());
  return Boolean(incident.agency_assignment_exists) || assignedAgencies.includes(agency);
}

function canPublishLocationForAgency(user, agencyType, incident, assignmentMemberId) {
  if (!canAccessIncidentForAgency(user, agencyType, incident, assignmentMemberId)) return false;

  const agency = String(agencyType || '').toUpperCase();
  const rowWithDbMember = assignmentMemberId
    ? { ...incident, db_assigned_member_id: assignmentMemberId }
    : incident;
  const { id, email, name } = extractAgencyAssignedMember(rowWithDbMember, agency);
  if (!id && !email && !name) {
    return isHeadOrSuperAdmin(user);
  }
  return isAssignedToResponderMember(rowWithDbMember, user, agency);
}

/**
 * GET /api/responder/members
 * Lists all Head and Member accounts belonging to the responder's agency.
 */
router.get('/members', authenticateToken, requireRole('RESPONDER', 'SUPER_ADMIN'), async (req, res) => {
  const callerAgency = await resolveAgencyForRequest(req, res);
  if (!callerAgency) return;
  const { agencyType, agencyName } = callerAgency;
  const requestedAgency = req.user.role === 'SUPER_ADMIN' && req.query.agency_type
    ? String(req.query.agency_type).toUpperCase().trim()
    : agencyType;
  if (!requestedAgency) return res.status(400).json({ error: 'agency_type is required' });

  try {
    const result = await db.query(
      `SELECT p.id, p.full_name, p.email, p.phone_number, p.responder_rank, p.account_status, p.created_at, t.team_type AS agency_type, t.team_name AS agency
       FROM profiles p
       JOIN responder_memberships rm ON rm.responder_profile_id = p.id AND rm.is_active = TRUE
       JOIN responder_teams t ON rm.responder_team_id = t.id
       WHERE t.team_type = $1 AND p.role = 'RESPONDER'
       ORDER BY p.created_at ASC`,
      [requestedAgency]
    );
    const members = result.rows.map((u) => {
      const extra = getUserExtraMeta(u.id);
      const rank = inferResponderRank(u, extra);
      return { ...u, responder_rank: rank };
    });
    return res.json({ agency_type: requestedAgency, agency_name: agencyName, total: members.length, members });
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Responder] Member list lookup failed:', error.message);
      return res.status(503).json({ error: 'Responder member list is temporarily unavailable' });
    }
    const members = fallbackAuthStore.listByAgency(requestedAgency);
    return res.json({ agency_type: requestedAgency, agency_name: agencyName, total: members.length, members });
  }
});

/**
 * POST /api/responder/members
 * Agency Head Account creates a new Member (or Head) account for their own agency.
 */
router.post('/members', authenticateToken, requireRole('RESPONDER', 'SUPER_ADMIN'), async (req, res) => {
  if (!isHeadOrSuperAdmin(req.user)) {
    return res.status(403).json({ error: 'Only an Agency Head Account or Super Admin can create responder member accounts.' });
  }

  const { full_name, email, phone, phone_number, password, responder_rank } = req.body;
  if (!full_name || !String(full_name).trim()) {
    return res.status(400).json({ error: 'Member full_name is required' });
  }
  if (!email || !String(email).includes('@')) {
    return res.status(400).json({ error: 'Valid member email is required' });
  }
  if (!password || String(password).length < 6) {
    return res.status(400).json({ error: 'Password must be at least 6 characters' });
  }

  const callerAgency = await resolveAgencyForRequest(req, res);
  if (!callerAgency) return;
  const targetAgencyType = (req.user.role === 'SUPER_ADMIN' && req.body.agency_type)
    ? String(req.body.agency_type).toUpperCase().trim()
    : callerAgency.agencyType;
  if (!targetAgencyType) return res.status(400).json({ error: 'agency_type is required' });
  const targetAgencyName = callerAgency.agencyName;
  const targetRank = String(responder_rank || 'MEMBER').toUpperCase().trim() === 'HEAD' ? 'HEAD' : 'MEMBER';
  const normalizedEmail = String(email).trim().toLowerCase();
  const normalizedPhone = (phone_number || phone) ? String(phone_number || phone).trim() : null;
  const passwordHash = await bcrypt.hash(String(password), 12);

  let client;
  try {
    client = await db.pool.connect();
    await client.query('BEGIN');

    const dup = await client.query('SELECT id FROM profiles WHERE LOWER(email) = LOWER($1)', [normalizedEmail]);
    if (dup.rows.length > 0) {
      await client.query('ROLLBACK');
      return res.status(409).json({ error: 'An account with this email already exists' });
    }

    const pRes = await client.query(
      `INSERT INTO profiles (full_name, email, phone_number, role, responder_rank, account_status)
       VALUES ($1, $2, $3, 'RESPONDER', $4, 'ACTIVE')
       RETURNING id, full_name, email, phone_number, role, responder_rank, account_status, created_at`,
      [String(full_name).trim(), normalizedEmail, normalizedPhone, targetRank]
    );
    const created = pRes.rows[0];

    await client.query(`INSERT INTO user_credentials (user_id, password_hash) VALUES ($1, $2)`, [created.id, passwordHash]);

    let teamId = callerAgency.teamId;
    if (!teamId) {
      const tRes = await client.query('SELECT id FROM responder_teams WHERE team_type = $1 LIMIT 1', [targetAgencyType]);
      if (tRes.rows.length > 0) teamId = tRes.rows[0].id;
    }
    if (teamId) {
      await client.query(
        `INSERT INTO responder_memberships (responder_profile_id, responder_team_id, is_active) VALUES ($1, $2, TRUE) ON CONFLICT DO NOTHING`,
        [created.id, teamId]
      );
    }

    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, 'AGENCY_MEMBER_CREATED', 'PROFILE', $2, $3)`,
      [req.user.id, created.id, JSON.stringify({ agency_type: targetAgencyType, responder_rank: targetRank, email: normalizedEmail })]
    );
    await client.query('COMMIT');

    setUserExtraMeta(created.id, { responder_rank: targetRank, agency_type: targetAgencyType });

    return res.status(201).json({
      message: `${targetAgencyType} ${targetRank.toLowerCase()} account created successfully`,
      member: {
        ...created,
        responder_rank: targetRank,
        agency_type: targetAgencyType,
        agency: targetAgencyName
      }
    });
  } catch (error) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Responder] Member creation failed:', error.message);
      return res.status(503).json({ error: 'Responder account creation is temporarily unavailable' });
    }
    if (fallbackAuthStore.findByLogin(normalizedEmail)) {
      return res.status(409).json({ error: 'An account with this email already exists' });
    }
    const created = fallbackAuthStore.createUser({
      full_name: String(full_name).trim(),
      email: normalizedEmail,
      phone_number: normalizedPhone,
      role: 'RESPONDER',
      responder_rank: targetRank,
      agency_type: targetAgencyType,
      agency: targetAgencyName,
      password_hash: passwordHash
    });
    fallbackDataStore.addAuditLog({
      actor_profile_id: req.user.id,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: 'AGENCY_MEMBER_CREATED',
      entity_type: 'PROFILE',
      entity_id: created.id,
      metadata: { agency_type: targetAgencyType, responder_rank: targetRank, email: normalizedEmail }
    });
    const { password_hash: _ph, ...safeMember } = created;
    return res.status(201).json({
      message: `${targetAgencyType} ${targetRank.toLowerCase()} account created successfully`,
      member: safeMember
    });
  } finally {
    if (client) client.release();
  }
});

/**
 * POST /api/responder/assign-member
 * Agency Head Account assigns a specific agency member to any report.
 */
router.post('/assign-member', authenticateToken, requireRole('RESPONDER', 'SUPER_ADMIN'), async (req, res) => {
  if (!isHeadOrSuperAdmin(req.user)) {
    return res.status(403).json({ error: 'Only an Agency Head Account or Super Admin can assign members to reports.' });
  }

  const idOrRef = String(req.body.incident_reference || req.body.report_id || req.body.incident_id || '').trim();
  const { member_id, member_name, member_email } = req.body;

  if (!idOrRef) {
    return res.status(400).json({ error: 'incident_reference or report_id is required' });
  }
  if (!member_id && !member_email && !member_name) {
    return res.status(400).json({ error: 'member_id, member_email, or member_name is required' });
  }

  const callerAgency = await resolveAgencyForRequest(req, res);
  if (!callerAgency) return;
  const agencyType = req.user.role === 'SUPER_ADMIN'
    ? String(req.body.agency_type || callerAgency.agencyType || '').toUpperCase()
    : String(callerAgency.agencyType || '').toUpperCase();
  if (!agencyType) return res.status(400).json({ error: 'agency_type is required' });

  let resolvedMember = {
    id: member_id || null,
    name: member_name || 'Assigned Member',
    email: member_email || null
  };

  if (process.env.NODE_ENV === 'production' && !member_id && !member_email) {
    return res.status(400).json({ error: 'member_id or member_email is required' });
  }
  if (member_id || member_email) {
    try {
      const membershipResult = req.user.role === 'RESPONDER' && callerAgency.teamId
        ? await db.query(
          `SELECT p.id, p.full_name, p.email
           FROM profiles p
           JOIN responder_memberships m ON m.responder_profile_id = p.id AND m.is_active = TRUE
           WHERE p.role = 'RESPONDER' AND p.account_status = 'ACTIVE'
             AND (($1 <> '' AND p.id::text = $1) OR ($2 <> '' AND LOWER(p.email) = LOWER($2)))
             AND m.responder_team_id = $3
           LIMIT 1`,
          [member_id || '', member_email || '', callerAgency.teamId]
        )
        : await db.query(
          `SELECT p.id, p.full_name, p.email
           FROM profiles p
           JOIN responder_memberships m ON m.responder_profile_id = p.id AND m.is_active = TRUE
           JOIN responder_teams t ON t.id = m.responder_team_id
           WHERE p.role = 'RESPONDER' AND p.account_status = 'ACTIVE'
             AND (($1 <> '' AND p.id::text = $1) OR ($2 <> '' AND LOWER(p.email) = LOWER($2)))
             AND t.team_type = $3
           LIMIT 1`,
          [member_id || '', member_email || '', agencyType]
        );
      if (membershipResult.rows.length === 0) {
        return res.status(403).json({ error: 'The selected responder is not an active member of this agency' });
      }
      resolvedMember = {
        id: membershipResult.rows[0].id,
        name: membershipResult.rows[0].full_name,
        email: membershipResult.rows[0].email
      };
    } catch (error) {
      if (process.env.NODE_ENV === 'production') {
        console.error('[ARMS Responder] Member membership lookup failed:', error.message);
        return res.status(503).json({ error: 'Responder membership is temporarily unavailable' });
      }
      const fallbackMember = member_id
        ? fallbackAuthStore.findById(member_id)
        : fallbackAuthStore.findByLogin(member_email);
      if (!fallbackMember || String(fallbackMember.agency_type || '').toUpperCase() !== agencyType) {
        return res.status(403).json({ error: 'The selected responder is not an active member of this agency' });
      }
      resolvedMember = { id: fallbackMember.id, name: fallbackMember.full_name, email: fallbackMember.email };
    }
  }

  if (process.env.NODE_ENV === 'production' && !resolvedMember.id) {
    return res.status(400).json({ error: 'A valid responder account is required for assignment' });
  }

  let incidentRef = idOrRef;
  let landmarkAddress = 'Valencia City, Bukidnon';

  try {
    const lookup = await db.query(
      `SELECT i.id, i.incident_reference, i.landmark_address, i.current_status,
              EXISTS (
                SELECT 1
                FROM incident_assignments a
                JOIN responder_teams t ON t.id = a.responder_team_id
                WHERE a.incident_id = i.id AND t.team_type = $2
                  AND a.assignment_status IN ('DISPATCHED', 'ACCEPTED', 'EN_ROUTE', 'ON_SCENE')
              ) AS agency_assignment_exists
       FROM incidents i
       WHERE i.incident_reference = $1 OR i.id::text = $1
       LIMIT 1`,
      [idOrRef, agencyType]
    );
    if (lookup.rows.length === 0) {
      return res.status(404).json({ error: 'Accident report not found' });
    }
    {
      const inc = lookup.rows[0];
      if (!isIncidentAssignedToAgency(inc, agencyType)) {
        return res.status(403).json({ error: 'This incident is not assigned to your agency' });
      }
      incidentRef = inc.incident_reference;
      landmarkAddress = inc.landmark_address || landmarkAddress;
      if (resolvedMember.id) {
        await db.query(
          `UPDATE incident_assignments a
           SET assigned_member_id = $1, assigned_by = $2
           FROM responder_teams t
           WHERE a.responder_team_id = t.id AND a.incident_id = $3
             AND t.team_type = $4
             AND a.assignment_status IN ('DISPATCHED', 'ACCEPTED', 'EN_ROUTE', 'ON_SCENE')`,
          [resolvedMember.id, req.user.id, inc.id, agencyType]
        );
      }
      if (['SUBMITTED', 'PENDING', 'VERIFIED'].includes(String(inc.current_status).toUpperCase())) {
        await db.query(`UPDATE incidents SET current_status = 'ASSIGNED', updated_at = CURRENT_TIMESTAMP WHERE id = $1`, [inc.id]);
      }
      await db.query(
        `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, 'AGENCY_MEMBER_ASSIGNED', 'INCIDENT', $2, $3)`,
        [req.user.id, inc.id, JSON.stringify({ ref: incidentRef, agency_type: agencyType, member: resolvedMember })]
      ).catch(() => {});
    }
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Responder] Incident member assignment failed:', error.message);
      return res.status(503).json({ error: 'Incident assignment is temporarily unavailable' });
    }
    const existing = fallbackDataStore.findIncident(idOrRef);
    if (!existing) {
      return res.status(404).json({ error: 'Accident report not found' });
    }
    if (!isIncidentAssignedToAgency(existing, agencyType)) {
      return res.status(403).json({ error: 'This incident is not assigned to your agency' });
    }
    incidentRef = existing.incident_reference;
    landmarkAddress = existing.landmark_address || landmarkAddress;
    const nextStatus = ['SUBMITTED', 'PENDING', 'VERIFIED'].includes(String(existing.current_status).toUpperCase())
      ? 'ASSIGNED'
      : existing.current_status;
    fallbackDataStore.updateIncident(idOrRef, {
      current_status: nextStatus,
      assigned_member_id: resolvedMember.id,
      assigned_member_name: resolvedMember.name,
      assigned_member_email: resolvedMember.email
    });
    fallbackDataStore.addAuditLog({
      actor_profile_id: req.user.id,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: 'AGENCY_MEMBER_ASSIGNED',
      entity_type: 'INCIDENT',
      entity_id: existing.id,
      metadata: { ref: incidentRef, agency_type: agencyType, member: resolvedMember }
    });
  }

  const currentExtra = getIncidentExtraMeta(incidentRef);
  const existingMap = currentExtra.assigned_members_by_agency || {};
  const updatedMap = {
    ...existingMap,
    [agencyType]: {
      id: resolvedMember.id,
      name: resolvedMember.name,
      email: resolvedMember.email,
      assigned_by: req.user.full_name,
      assigned_at: new Date().toISOString()
    }
  };
  const existingAgencies = Array.isArray(currentExtra.assigned_agencies) ? currentExtra.assigned_agencies : [];
  const mergedAgencies = existingAgencies.includes(agencyType) ? existingAgencies : [...existingAgencies, agencyType];

  setIncidentExtraMeta(incidentRef, {
    assigned_agencies: mergedAgencies,
    assigned_members_by_agency: updatedMap,
    assigned_member_id: resolvedMember.id,
    assigned_member_name: resolvedMember.name,
    assigned_member_email: resolvedMember.email
  });

  appendIncidentNote(incidentRef, {
    agency: agencyType,
    author: req.user.full_name,
    note: `Head Account assigned ${resolvedMember.name} (${agencyType}) to handle this report.`,
    timestamp: new Date().toISOString()
  });

  if (resolvedMember.id) {
    notify({
      userId: resolvedMember.id,
      title: `Assigned to Report #${incidentRef}`,
      message: `${req.user.full_name} assigned you to respond at ${landmarkAddress}.`,
      type: 'dispatch',
      relatedId: incidentRef
    }).catch(() => {});
  }

  return res.json({
    message: `Assigned ${resolvedMember.name} to report #${incidentRef}`,
    report_id: incidentRef,
    agency_type: agencyType,
    assigned_member: updatedMap[agencyType]
  });
});

async function handleUpdateResponse(req, res) {
  const idOrRef = req.params.id || req.body.assignment_id || req.body.incident_reference || req.body.report_id;
  const rawStatus = req.body.new_status || req.body.response_status || req.body.status;
  const notes = req.body.notes ? String(req.body.notes).trim() : '';
  const declineReason = req.body.decline_reason ? String(req.body.decline_reason).trim() : '';

  if (!idOrRef || (!rawStatus && !notes)) {
    return res.status(400).json({ error: 'Incident/assignment identifier and status or notes are required' });
  }

  const normalizedStatus = rawStatus ? String(rawStatus).toUpperCase().trim() : null;
  if (normalizedStatus && !ALLOWED_RESPONDER_STATUSES.includes(normalizedStatus)) {
    return res.status(400).json({ error: `Invalid status. Allowed: ${ALLOWED_RESPONDER_STATUSES.join(', ')}` });
  }
  if (normalizedStatus === 'DECLINED' && !declineReason) {
    return res.status(400).json({ error: 'A valid decline_reason is required when declining a dispatch' });
  }

  const responderId = req.user.id;
  let agencyName = req.user.agency || 'Responder Unit';
  let agencyType = req.user.agency_type || 'RESPONDER';
  let responderTeamId = null;

  let dbAssignmentStatus = null;
  let incidentNewStatus = null;
  if (normalizedStatus) {
    if (normalizedStatus === 'DECLINED') { dbAssignmentStatus = 'DECLINED'; incidentNewStatus = 'VERIFIED'; }
    else if (normalizedStatus === 'ACCEPTED' || normalizedStatus === 'PENDING') { dbAssignmentStatus = 'ACCEPTED'; incidentNewStatus = 'ACCEPTED'; }
    else if (normalizedStatus === 'EN_ROUTE' || normalizedStatus === 'RESPONDING') { dbAssignmentStatus = 'EN_ROUTE'; incidentNewStatus = 'RESPONDING'; }
    else if (normalizedStatus === 'ON_SCENE') { dbAssignmentStatus = 'ON_SCENE'; incidentNewStatus = 'ON_SCENE'; }
    else if (normalizedStatus === 'COMPLETED' || normalizedStatus === 'RESOLVED') { dbAssignmentStatus = 'RESOLVED'; incidentNewStatus = 'RESOLVED'; }
    else if (normalizedStatus === 'REFERRED') { dbAssignmentStatus = 'RESOLVED'; incidentNewStatus = 'RESPONDING'; }
  }

  let row = null;
  let client;
  try {
    client = await db.pool.connect();
    await client.query('BEGIN');

    if (req.user.role === 'RESPONDER') {
      const membershipResult = await client.query(
        `SELECT m.responder_team_id, t.team_name, t.team_type
         FROM responder_memberships m
         JOIN responder_teams t ON t.id = m.responder_team_id
         WHERE m.responder_profile_id = $1 AND m.is_active = TRUE
         LIMIT 1`,
        [responderId]
      );
      if (membershipResult.rows.length === 0) {
        await client.query('ROLLBACK');
        return res.status(403).json({ error: 'An active responder team membership is required' });
      }
      responderTeamId = membershipResult.rows[0].responder_team_id;
      agencyName = membershipResult.rows[0].team_name;
      agencyType = membershipResult.rows[0].team_type;
    }

    const lookup = req.user.role === 'RESPONDER'
      ? await client.query(
        `SELECT a.id AS assignment_id, a.assignment_status, a.assigned_member_id,
                i.id AS incident_id, i.incident_reference, i.reporter_user_id, i.current_status AS incident_current_status, i.landmark_address
         FROM incidents i
         LEFT JOIN incident_assignments a
           ON a.incident_id = i.id AND a.responder_team_id = $2
         WHERE a.id::text = $1 OR i.incident_reference = $1 OR i.id::text = $1
         ORDER BY a.assigned_at DESC NULLS LAST
         LIMIT 1`,
        [String(idOrRef).trim(), responderTeamId]
      )
      : await client.query(
        `SELECT a.id AS assignment_id, a.assignment_status, a.assigned_member_id,
                i.id AS incident_id, i.incident_reference, i.reporter_user_id, i.current_status AS incident_current_status, i.landmark_address
         FROM incidents i
         LEFT JOIN incident_assignments a ON a.incident_id = i.id
         WHERE a.id::text = $1 OR i.incident_reference = $1 OR i.id::text = $1
         ORDER BY a.assigned_at DESC NULLS LAST
         LIMIT 1`,
        [String(idOrRef).trim()]
      );
    if (lookup.rows.length === 0) {
      await client.query('ROLLBACK');
      return res.status(404).json({ error: 'Assignment or incident record not found' });
    }
    row = lookup.rows[0];
    if (!canAccessIncidentForAgency(req.user, agencyType, row, row.assigned_member_id)) {
      await client.query('ROLLBACK');
      return res.status(403).json({ error: 'This incident is not assigned to your team or responder account' });
    }
    if (!incidentNewStatus) incidentNewStatus = row.incident_current_status;

    if (normalizedStatus && row.assignment_id && dbAssignmentStatus) {
      if (dbAssignmentStatus === 'DECLINED') {
        await client.query(`UPDATE incident_assignments SET assignment_status = 'DECLINED', decline_reason = $1 WHERE id = $2`, [declineReason, row.assignment_id]);
      } else if (dbAssignmentStatus === 'ACCEPTED') {
        await client.query(`UPDATE incident_assignments SET assignment_status = 'ACCEPTED', accepted_at = CURRENT_TIMESTAMP WHERE id = $1`, [row.assignment_id]);
      } else if (dbAssignmentStatus === 'EN_ROUTE') {
        await client.query(`UPDATE incident_assignments SET assignment_status = 'EN_ROUTE', en_route_at = CURRENT_TIMESTAMP WHERE id = $1`, [row.assignment_id]);
      } else if (dbAssignmentStatus === 'ON_SCENE') {
        await client.query(`UPDATE incident_assignments SET assignment_status = 'ON_SCENE', on_scene_at = CURRENT_TIMESTAMP WHERE id = $1`, [row.assignment_id]);
      } else if (dbAssignmentStatus === 'RESOLVED') {
        await client.query(`UPDATE incident_assignments SET assignment_status = 'RESOLVED', completed_at = CURRENT_TIMESTAMP WHERE id = $1`, [row.assignment_id]);
      }
    }

    if (normalizedStatus === 'REFERRED') {
      const medTeamRes = await client.query(
        `SELECT id FROM responder_teams WHERE team_type = 'MEDICAL_EMS' LIMIT 1`
      );
      if (medTeamRes.rows.length > 0) {
        const medTeamId = medTeamRes.rows[0].id;
        const existingMedAssign = await client.query(
          `SELECT id FROM incident_assignments
           WHERE incident_id = $1 AND responder_team_id = $2
             AND assignment_status IN ('DISPATCHED', 'ACCEPTED', 'EN_ROUTE', 'ON_SCENE')
           LIMIT 1`,
          [row.incident_id, medTeamId]
        );
        if (existingMedAssign.rows.length === 0) {
          await client.query(
            `INSERT INTO incident_assignments (incident_id, responder_team_id, assigned_by, assignment_status)
             VALUES ($1, $2, $3, 'DISPATCHED')`,
            [row.incident_id, medTeamId, responderId]
          );
        }
      }
    }

    if (normalizedStatus) {
      await client.query(`UPDATE incidents SET current_status = $1, updated_at = CURRENT_TIMESTAMP WHERE id = $2`, [incidentNewStatus, row.incident_id]);
      await client.query(
        `INSERT INTO incident_status_history (incident_id, previous_status, new_status, changed_by, change_reason) VALUES ($1, $2, $3, $4, $5)`,
        [row.incident_id, row.incident_current_status, incidentNewStatus, responderId, `${agencyType} -> ${normalizedStatus}`]
      );
    }

    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, $2, 'INCIDENT', $3, $4)`,
      [responderId, normalizedStatus ? `RESPONDER_STATUS_${normalizedStatus}` : 'RESPONDER_NOTE_ADDED', row.incident_id, JSON.stringify({ ref: row.incident_reference, agency: agencyType, status: normalizedStatus, notes })]
    );

    await client.query('COMMIT');
  } catch (error) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Responder] Status update failed:', error.message);
      return res.status(503).json({ error: 'Responder status service is temporarily unavailable' });
    }
    const existing = fallbackDataStore.findIncident(idOrRef);
    if (!existing) return res.status(404).json({ error: 'Assignment or incident record not found' });
    if (!canAccessIncidentForAgency(req.user, agencyType, existing, null)) {
      return res.status(403).json({ error: 'This incident is not assigned to your team or responder account' });
    }
    if (!incidentNewStatus) incidentNewStatus = existing.current_status;
    const nextAgencies = normalizedStatus === 'REFERRED'
      ? Array.from(new Set([...(existing.assigned_agencies || []), 'MEDICAL_EMS']))
      : existing.assigned_agencies;
    const updated = fallbackDataStore.updateIncident(idOrRef, {
      ...(normalizedStatus ? {
        current_status: incidentNewStatus,
        assignment_status: dbAssignmentStatus || existing.assignment_status,
        assigned_agencies: nextAgencies
      } : {})
    });
    row = {
      assignment_id: updated.assignment_id,
      assignment_status: updated.assignment_status,
      incident_id: updated.id,
      incident_reference: updated.incident_reference,
      reporter_user_id: updated.reporter_user_id,
      landmark_address: updated.landmark_address
    };
    fallbackDataStore.addAuditLog({
      actor_profile_id: responderId,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: normalizedStatus ? `RESPONDER_STATUS_${normalizedStatus}` : 'RESPONDER_NOTE_ADDED',
      entity_type: 'INCIDENT',
      entity_id: row.incident_id,
      metadata: { ref: row.incident_reference, agency: agencyType, status: normalizedStatus, notes }
    });
  } finally {
    if (client) client.release();
  }

  if (notes) {
    appendIncidentNote(row.incident_reference, {
      agency: agencyType,
      author: req.user.full_name,
      note: notes,
      timestamp: new Date().toISOString()
    });
  }

  if (normalizedStatus === 'REFERRED') {
    setIncidentExtraMeta(row.incident_reference, {
      referred_to: 'MEDICAL_CENTER',
      referred_from: agencyName,
      assigned_agencies: ['MEDICAL_EMS']
    });
    notify({
      targetAgency: 'MEDICAL_EMS',
      title: `Incoming Hospital Referral #${row.incident_reference}`,
      message: `${agencyName} referred a casualty case from ${row.landmark_address || 'Valencia City'}. ${notes}`,
      type: 'dispatch',
      relatedId: row.incident_reference
    }).catch(() => {});
  }

  if (row.reporter_user_id && normalizedStatus) {
    notify({
      userId: row.reporter_user_id,
      title: `Report #${row.incident_reference} Update`,
      message: `${agencyName} updated response status to ${normalizedStatus.replace(/_/g, ' ')}.`,
      type: 'status_update',
      relatedId: row.incident_reference
    }).catch(() => {});
  }

  return res.json({
    message: normalizedStatus ? `Response status updated to ${normalizedStatus}` : 'Responder note saved successfully',
    assignment_id: row.assignment_id,
    incident_id: row.incident_id,
    report_id: row.incident_reference,
    response_status: normalizedStatus || row.assignment_status,
    incident_status: normalizedStatus === 'REFERRED' ? 'REFERRED' : incidentNewStatus
  });
}

router.post('/status', authenticateToken, requireRole('RESPONDER', 'SUPER_ADMIN'), handleUpdateResponse);
router.patch('/:id', authenticateToken, requireRole('RESPONDER', 'SUPER_ADMIN'), handleUpdateResponse);

router.post('/location', authenticateToken, requireRole('RESPONDER'), async (req, res) => {
  const { incident_reference, latitude, longitude } = req.body;
  const lat = parseFloat(latitude);
  const lng = parseFloat(longitude);
  if (!incident_reference || isNaN(lat) || isNaN(lng)) {
    return res.status(400).json({ error: 'incident_reference, latitude, and longitude are required' });
  }

  if (lat < 7.75 || lat > 8.05 || lng < 124.95 || lng > 125.25) {
    return res.status(400).json({ error: 'Location is outside the Valencia City service area' });
  }

  const ref = incident_reference.trim();
  let agencyType = String(req.user.agency_type || '').toUpperCase();
  let incident;
  let databaseAvailable = true;
  try {
    const membershipResult = await db.query(
      `SELECT m.responder_team_id, t.team_type
       FROM responder_memberships m
       JOIN responder_teams t ON t.id = m.responder_team_id
       WHERE m.responder_profile_id = $1 AND m.is_active = TRUE
       LIMIT 1`,
      [req.user.id]
    );
    if (membershipResult.rows.length === 0) {
      return res.status(403).json({ error: 'An active responder team membership is required' });
    }
    const membership = membershipResult.rows[0];
    agencyType = String(membership.team_type || '').toUpperCase();
    const incidentResult = await db.query(
      `SELECT i.id, i.incident_reference,
              a.id AS assignment_id, a.assigned_member_id
       FROM incidents i
       LEFT JOIN incident_assignments a
         ON a.incident_id = i.id AND a.responder_team_id = $2
       WHERE i.incident_reference = $1
       LIMIT 1`,
      [ref, membership.responder_team_id]
    );
    incident = incidentResult.rows[0] || null;
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Location] PostgreSQL assignment check failed:', error.message);
      return res.status(503).json({ error: 'Responder location service is temporarily unavailable' });
    }
    databaseAvailable = false;
    console.warn('[ARMS Location] PostgreSQL assignment check failed; checking fallback data:', error.message);
    incident = fallbackDataStore.findIncident(ref);
  }

  if (!incident) return res.status(404).json({ error: 'Incident not found' });
  if (!canPublishLocationForAgency(req.user, agencyType, incident, databaseAvailable ? incident.assigned_member_id : null)) {
    return res.status(403).json({ error: 'This incident is not assigned to your team or responder account' });
  }

  if (databaseAvailable) {
    try {
      await db.query(
        `INSERT INTO responder_live_locations (incident_reference, responder_id, agency_type, latitude, longitude, updated_at)
         VALUES ($1, $2, $3, $4, $5, CURRENT_TIMESTAMP)
         ON CONFLICT (incident_reference)
         DO UPDATE SET responder_id = EXCLUDED.responder_id, agency_type = EXCLUDED.agency_type,
                       latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude, updated_at = CURRENT_TIMESTAMP`,
        [ref, req.user.id, agencyType, lat, lng]
      );
    } catch (error) {
      if (process.env.NODE_ENV === 'production') {
        console.error('[ARMS Location] PostgreSQL live-location write failed:', error.message);
        return res.status(503).json({ error: 'Responder location could not be saved' });
      }
      console.warn('[ARMS Location] PostgreSQL live-location write failed; storing fallback location:', error.message);
    }
  }

  fallbackDataStore.saveLiveLocation(ref, req.user.id, agencyType, lat, lng);

  return res.json({
    message: 'Responder live location updated',
    incident_reference: ref,
    latitude: lat,
    longitude: lng
  });
});

module.exports = router;
