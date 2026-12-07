const express = require('express');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const db = require('../config/db');
const { authenticateToken, requireRole } = require('../middleware/auth');
const { uploadMiddleware } = require('../middleware/upload');
const {
  setIncidentExtraMeta,
  getIncidentExtraMeta,
  appendIncidentNote,
  notify
} = require('../services/fcmService');
const fallbackDataStore = require('../services/fallbackDataStore');

const router = express.Router();

function saveBase64Media(base64Str, incidentRef) {
  if (!base64Str || typeof base64Str !== 'string' || !base64Str.trim()) return null;
  try {
    const cleaned = base64Str.replace(/^data:image\/\w+;base64,/, '').trim();
    const uploadsDir = path.join(__dirname, '..', '..', 'uploads');
    if (!fs.existsSync(uploadsDir)) {
      fs.mkdirSync(uploadsDir, { recursive: true });
    }
    const fileName = `${incidentRef}_${Date.now()}.jpg`;
    fs.writeFileSync(path.join(uploadsDir, fileName), Buffer.from(cleaned, 'base64'));
    return `/uploads/${fileName}`;
  } catch (e) {
    return null;
  }
}

const ALLOWED_INCIDENT_TYPES = [
  'ROAD_ACCIDENT',
  'FIRE',
  'MEDICAL_EMERGENCY',
  'CRIME_SECURITY',
  'DISASTER_RESCUE',
  'OTHER_EMERGENCY'
];

const PUBLIC_MAP_STATUSES = new Set([
  'VERIFIED',
  'ASSIGNED',
  'ACCEPTED',
  'RESPONDING',
  'ON_SCENE'
]);
const ACTIVE_RESPONDER_ASSIGNMENT_STATUSES = new Set([
  'DISPATCHED',
  'ACCEPTED',
  'EN_ROUTE',
  'ON_SCENE'
]);

function normalizeIncidentType(rawType) {
  if (!rawType) return 'ROAD_ACCIDENT';
  const upper = String(rawType).toUpperCase().trim().replace(/[\s-]+/g, '_');
  if (ALLOWED_INCIDENT_TYPES.includes(upper)) return upper;
  if (upper.includes('FIRE')) return 'FIRE';
  if (upper.includes('MED')) return 'MEDICAL_EMERGENCY';
  if (upper.includes('CRIME') || upper.includes('POLICE')) return 'CRIME_SECURITY';
  if (upper.includes('RESCUE') || upper.includes('DISASTER')) return 'DISASTER_RESCUE';
  return 'ROAD_ACCIDENT';
}

function normalizeAgencyTeamType(rawAgency) {
  const s = String(rawAgency || '').toUpperCase().trim();
  if (s.includes('PNP') || s.includes('POLICE')) return 'PNP';
  if (s.includes('RED_CROSS') || s.includes('REDCROSS') || s.includes('RED CROSS')) return 'RED_CROSS';
  if (s.includes('BFP') || s.includes('FIRE')) return 'BFP';
  if (s.includes('MED') || s.includes('HOSPITAL')) return 'MEDICAL_EMS';
  return 'PNP';
}

function parseRespondersField(raw) {
  if (Array.isArray(raw)) return raw;
  if (typeof raw === 'string' && raw.trim()) {
    try {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) return parsed;
    } catch (_) {
      return raw.split(',').map((x) => x.trim()).filter(Boolean);
    }
  }
  return [];
}

function generateIncidentReference() {
  const randomNum = Math.floor(10000 + Math.random() * 90000);
  return `RPT-${randomNum}`;
}

function collectUploadedPhotoUrls(req, incidentRef) {
  const urls = [];
  if (Array.isArray(req.files)) {
    for (const f of req.files) {
      if (f && f.filename) urls.push(`/uploads/${f.filename}`);
    }
  }
  const b64 = saveBase64Media(req.body && req.body.photo_base64, incidentRef);
  if (b64) urls.push(b64);
  return urls;
}

function enrichIncidentRow(row) {
  if (!row) return row;
  const extra = getIncidentExtraMeta(row.incident_reference);
  return {
    ...row,
    report_id: row.incident_reference,
    accident_type: row.incident_type,
    location_description: row.landmark_address,
    barangay: extra.barangay || (row.landmark_address ? String(row.landmark_address).split(',')[0].trim() : 'Poblacion'),
    number_of_vehicles: extra.number_of_vehicles ?? 1,
    number_of_people: extra.number_of_people ?? 1,
    number_of_injured: extra.number_of_injured ?? 0,
    image_urls: Array.isArray(extra.image_urls) ? extra.image_urls : [],
    assigned_agencies: Array.isArray(extra.assigned_agencies) && extra.assigned_agencies.length > 0
      ? extra.assigned_agencies
      : (Array.isArray(row.assigned_agencies) ? row.assigned_agencies : []),
    requested_agencies: Array.isArray(extra.requested_agencies) ? extra.requested_agencies : [],
    referred_to: extra.referred_to || null,
    referred_from: extra.referred_from || null,
    assigned_members_by_agency: extra.assigned_members_by_agency || row.assigned_members_by_agency || {},
    assigned_member_name: extra.assigned_member_name || row.assigned_member_name || null,
    assigned_member_email: extra.assigned_member_email || row.assigned_member_email || null,
    notes: Array.isArray(extra.notes) ? extra.notes : [],
    status: row.current_status
  };
}

function sanitizePublicMapIncident(row) {
  if (!row || !String(row.incident_reference || '').trim()
    || row.latitude == null || row.longitude == null
    || String(row.latitude).trim() === '' || String(row.longitude).trim() === '') return null;

  const latitude = Number(row.latitude);
  const longitude = Number(row.longitude);
  if (!Number.isFinite(latitude) || !Number.isFinite(longitude)
    || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
    return null;
  }

  return {
  incident_reference: String(row.incident_reference).trim(),
    incident_type: normalizeIncidentType(row.incident_type),
    current_status: String(row.current_status || '').toUpperCase(),
    latitude: Math.round(latitude * 1000) / 1000,
    longitude: Math.round(longitude * 1000) / 1000,
    created_at: row.created_at || row.submitted_at || null
  };
}

function isOwnedIncidentBy(row, userId) {
  return String(row.reporter_user_id || '') === String(userId)
    || String(row.linked_by_user_id || '') === String(userId);
}

/**
 * POST /api/reports & POST /api/incidents
 * Authenticated Citizen accident report submission (Section 5, 14, 15, 16)
 */
router.post('/', authenticateToken, requireRole('CITIZEN'), uploadMiddleware, async (req, res) => {
  const rawType = req.body.incident_type || req.body.accident_type || 'ROAD_ACCIDENT';
  const incidentType = normalizeIncidentType(rawType);
  const { description, latitude, longitude, location_accuracy, landmark_address, location_description, barangay, captured_at } = req.body;
  const selectedResponders = parseRespondersField(req.body.selected_responders || req.body.agencies);

  let lat = null;
  let lng = null;
  let accuracy = null;

  if (latitude !== undefined && latitude !== null && longitude !== undefined && longitude !== null && latitude !== '' && longitude !== '') {
    lat = parseFloat(latitude);
    lng = parseFloat(longitude);
    if (isNaN(lat) || lat < -90 || lat > 90) return res.status(400).json({ error: 'Latitude must be between -90 and 90 degrees' });
    if (isNaN(lng) || lng < -180 || lng > 180) return res.status(400).json({ error: 'Longitude must be between -180 and 180 degrees' });
  }

  if (location_accuracy !== undefined && location_accuracy !== null && location_accuracy !== '') {
    accuracy = parseFloat(location_accuracy);
    if (isNaN(accuracy) || accuracy < 0) accuracy = 0;
  }

  const incidentRef = generateIncidentReference();
  const captureTime = captured_at ? new Date(captured_at) : new Date();
  const reporterUserId = req.user.id;
  const imageUrls = collectUploadedPhotoUrls(req, incidentRef);
  const finalAddress = landmark_address || location_description || (barangay ? `${barangay}, Valencia City, Bukidnon` : 'Valencia City, Bukidnon');
  const vehiclesCount = Math.max(0, parseInt(req.body.number_of_vehicles ?? '1', 10) || 1);
  const peopleCount = Math.max(1, parseInt(req.body.number_of_people ?? '1', 10) || 1);
  const injuredCount = Math.max(0, parseInt(req.body.number_of_injured ?? '0', 10) || 0);
  const requestedAgencies = selectedResponders.map(normalizeAgencyTeamType);
  const assignedAgencies = [];
  const initialStatus = 'SUBMITTED';

  let newIncident = null;
  let client;
  try {
    client = await db.pool.connect();
    await client.query('BEGIN');

    const incidentResult = await client.query(
      `INSERT INTO incidents
       (incident_reference, reporter_user_id, incident_type, description, latitude, longitude, location_accuracy, landmark_address, captured_at, submitted_at, current_status)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, CURRENT_TIMESTAMP, $10)
       RETURNING id, incident_reference, incident_type, description, latitude, longitude, landmark_address, current_status, submitted_at, created_at`,
      [incidentRef, reporterUserId, incidentType, description || null, lat, lng, accuracy, finalAddress, captureTime, initialStatus]
    );

    newIncident = incidentResult.rows[0];

    for (const imgPath of imageUrls) {
      await client.query('SAVEPOINT sp_citizen_media');
      await client.query(
        `INSERT INTO incident_media (incident_id, storage_path, media_type, captured_at, upload_status)
         VALUES ($1, $2, 'IMAGE', $3, 'COMPLETED')`,
        [newIncident.id, imgPath, captureTime]
      ).catch(async () => {
        await client.query('ROLLBACK TO SAVEPOINT sp_citizen_media');
      });
    }

    await client.query(
      `INSERT INTO incident_status_history (incident_id, previous_status, new_status, changed_by, change_reason)
       VALUES ($1, NULL, $2, $3, 'CITIZEN_EMERGENCY_REPORT')`,
      [newIncident.id, initialStatus, reporterUserId]
    );

    await client.query('COMMIT');
  } catch (txErr) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Reports] Incident submission failed:', txErr.message);
      return res.status(503).json({ error: 'Incident reporting is temporarily unavailable' });
    }
    newIncident = fallbackDataStore.createIncident({
      incident_reference: incidentRef,
      reporter_user_id: reporterUserId,
      reporter_name: req.user.full_name,
      incident_type: incidentType,
      description: description || null,
      latitude: lat,
      longitude: lng,
      location_accuracy: accuracy,
      landmark_address: finalAddress,
      captured_at: captureTime,
      current_status: initialStatus,
      assigned_agencies: assignedAgencies
    });
    fallbackDataStore.addAuditLog({
      actor_profile_id: reporterUserId,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: 'CITIZEN_REPORT_SUBMITTED',
      entity_type: 'INCIDENT',
      entity_id: newIncident.id,
      metadata: { ref: incidentRef, incident_type: incidentType }
    });
  } finally {
    if (client) client.release();
  }

  setIncidentExtraMeta(incidentRef, {
    reporter_name: req.user.full_name,
    barangay: barangay || String(finalAddress).split(',')[0].trim(),
    number_of_vehicles: vehiclesCount,
    number_of_people: peopleCount,
    number_of_injured: injuredCount,
    image_urls: imageUrls,
    requested_agencies: requestedAgencies,
    assigned_agencies: assignedAgencies
  });

  notify({
    userId: reporterUserId,
    title: `Report #${incidentRef} Submitted`,
    message: `Your accident report at ${finalAddress} has been received and queued for response.`,
    type: 'status_update',
    relatedId: incidentRef
  }).catch(() => {});

  notify({
    targetRole: 'SUPER_ADMIN',
    title: `New Citizen Report #${incidentRef}`,
    message: `${req.user.full_name} reported ${incidentType.replace(/_/g, ' ')} at ${finalAddress}`,
    type: 'dispatch',
    relatedId: incidentRef
  }).catch(() => {});

  return res.status(201).json({
    message: 'Citizen emergency report submitted successfully',
    incident_reference: newIncident.incident_reference,
    report_id: newIncident.incident_reference,
    photo_url: imageUrls[0] || null,
    image_urls: imageUrls,
    requested_agencies: requestedAgencies,
    incident: enrichIncidentRow(newIncident)
  });
});

async function handleMyReports(req, res) {
  const page = parseInt(req.query.page || '1', 10);
  const limit = Math.min(parseInt(req.query.limit || '20', 10), 50);
  const offset = (Math.max(page, 1) - 1) * limit;
  const userId = req.user.id;

  try {
    const reportsResult = await db.query(
      `SELECT id, incident_reference, incident_type, description, latitude, longitude, landmark_address, current_status, captured_at, submitted_at, created_at
       FROM incidents
       WHERE reporter_user_id = $1 OR linked_by_user_id = $1
       ORDER BY created_at DESC
       LIMIT $2 OFFSET $3`,
      [userId, limit, offset]
    );
    const enriched = reportsResult.rows.map(enrichIncidentRow);
    return res.json({ page, limit, total: enriched.length, reports: enriched });
  } catch (_) {
    const list = fallbackDataStore.listIncidentsForCitizen(userId).slice(offset, offset + limit).map(enrichIncidentRow);
    return res.json({ page, limit, total: list.length, reports: list });
  }
}

async function handlePublicMap(req, res) {
  const userId = req.user.id;
  const statuses = Array.from(PUBLIC_MAP_STATUSES);
  let rows;

  try {
    const result = await db.query(
      `SELECT incident_reference, incident_type, latitude, longitude, current_status,
              created_at, submitted_at, reporter_user_id, linked_by_user_id
       FROM incidents
       WHERE UPPER(current_status) = ANY($2::text[])
          OR reporter_user_id = $1
          OR linked_by_user_id = $1
       ORDER BY created_at DESC`,
      [userId, statuses]
    );
    rows = result.rows;
  } catch (_) {
    rows = fallbackDataStore.listAllIncidents().filter((row) => {
      const status = String(row.current_status || '').toUpperCase();
      return PUBLIC_MAP_STATUSES.has(status) || isOwnedIncidentBy(row, userId);
    });
  }

  const reports = rows.map(sanitizePublicMapIncident).filter(Boolean);
  return res.json({ total: reports.length, reports });
}

router.get('/public-map', authenticateToken, requireRole('CITIZEN'), handlePublicMap);
router.get('/my-reports', authenticateToken, handleMyReports);
router.get('/mine', authenticateToken, handleMyReports);

router.get('/', authenticateToken, requireRole('SUPER_ADMIN', 'RESPONDER'), async (req, res) => {
  try {
    if (req.user.role === 'SUPER_ADMIN') {
      const allRes = await db.query(
        `SELECT i.id, i.incident_reference, i.incident_type, i.description, i.latitude, i.longitude,
                i.landmark_address, i.current_status, i.submitted_at, i.created_at,
                p.full_name AS reporter_name
         FROM incidents i
         LEFT JOIN profiles p ON i.reporter_user_id = p.id
         ORDER BY i.created_at DESC
         LIMIT 100`
      );
      const reports = allRes.rows.map(enrichIncidentRow);
      return res.json({ total: reports.length, reports });
    }

    const memb = await db.query(
      `SELECT m.responder_team_id, t.team_type
       FROM responder_memberships m
       JOIN responder_teams t ON m.responder_team_id = t.id
       WHERE m.responder_profile_id = $1 AND m.is_active = TRUE
       LIMIT 1`,
      [req.user.id]
    );
    if (memb.rows.length === 0) return res.json({ total: 0, reports: [] });

    const { responder_team_id: teamId, team_type: teamType } = memb.rows[0];
    const allRes = await db.query(
      `SELECT DISTINCT i.id, i.incident_reference, i.incident_type, i.description, i.latitude, i.longitude,
              i.landmark_address, i.current_status, i.submitted_at, i.created_at,
              p.full_name AS reporter_name, a.id AS assignment_id, a.assignment_status
       FROM incidents i
       LEFT JOIN incident_assignments a ON a.incident_id = i.id AND a.responder_team_id = $1
       LEFT JOIN profiles p ON i.reporter_user_id = p.id
       ORDER BY i.created_at DESC
       LIMIT 100`,
      [teamId]
    );

    const filtered = allRes.rows
      .map(enrichIncidentRow)
      .filter((r) => r.assignment_id || (Array.isArray(r.assigned_agencies) && r.assigned_agencies.includes(teamType)) || (teamType === 'MEDICAL_EMS' && r.referred_to === 'MEDICAL_CENTER'));
    return res.json({ total: filtered.length, agency_type: teamType, reports: filtered });
  } catch (_) {
    const all = fallbackDataStore.listAllIncidents().map(enrichIncidentRow);
    if (req.user.role === 'SUPER_ADMIN') {
      return res.json({ total: all.length, reports: all });
    }
    const teamType = String(req.user.agency_type || 'PNP').toUpperCase();
    const filtered = all.filter((r) => (Array.isArray(r.assigned_agencies) && r.assigned_agencies.includes(teamType)) || (teamType === 'MEDICAL_EMS' && r.referred_to === 'MEDICAL_CENTER'));
    return res.json({ total: filtered.length, agency_type: teamType, reports: filtered });
  }
});

router.patch('/:id/verify', authenticateToken, requireRole('SUPER_ADMIN', 'RESPONDER'), async (req, res) => {
  const idOrRef = String(req.params.id || '').trim();
  const { verified, status, reason } = req.body;

  if (req.user.role === 'RESPONDER') {
    let isPnp = String(req.user.agency_type || '').toUpperCase() === 'PNP';
    if (!isPnp) {
      try {
        const pnpCheck = await db.query(
          `SELECT t.team_type FROM responder_memberships m
           JOIN responder_teams t ON m.responder_team_id = t.id
           WHERE m.responder_profile_id = $1 AND m.is_active = TRUE`,
          [req.user.id]
        );
        isPnp = pnpCheck.rows.some((r) => String(r.team_type).toUpperCase() === 'PNP');
      } catch (_) {}
    }
    if (!isPnp) {
      return res.status(403).json({ error: 'Only PNP or Super Admin can verify or reject incident reports' });
    }
  }

  const isVerified = typeof verified === 'boolean'
    ? verified
    : String(status || 'VERIFIED').toUpperCase() !== 'REJECTED';
  const newStatus = isVerified ? 'VERIFIED' : 'REJECTED';
  const noteReason = reason ? String(reason).trim() : (isVerified ? 'Report verified' : 'Report rejected');

  let inc = null;
  let client;
  try {
    client = await db.pool.connect();
    await client.query('BEGIN');

    const lookup = await client.query(
      `SELECT id, incident_reference, reporter_user_id, current_status
       FROM incidents
       WHERE incident_reference = $1 OR id::text = $1
       FOR UPDATE`,
      [idOrRef]
    );

    if (lookup.rows.length === 0) {
      await client.query('ROLLBACK');
      return res.status(404).json({ error: 'Accident report not found' });
    }

    inc = lookup.rows[0];
    await client.query(`UPDATE incidents SET current_status = $1, updated_at = CURRENT_TIMESTAMP WHERE id = $2`, [newStatus, inc.id]);
    await client.query(
      `INSERT INTO incident_status_history (incident_id, previous_status, new_status, changed_by, change_reason) VALUES ($1, $2, $3, $4, $5)`,
      [inc.id, inc.current_status, newStatus, req.user.id, noteReason]
    );
    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, $2, 'INCIDENT', $3, $4)`,
      [req.user.id, isVerified ? 'REPORT_VERIFIED' : 'REPORT_REJECTED', inc.id, JSON.stringify({ ref: inc.incident_reference, reason: noteReason })]
    );
    await client.query('COMMIT');
  } catch (error) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Reports] Verification update failed:', error.message);
      return res.status(503).json({ error: 'Report verification is temporarily unavailable' });
    }
    inc = fallbackDataStore.updateIncident(idOrRef, { current_status: newStatus });
    if (!inc) return res.status(404).json({ error: 'Accident report not found' });
    fallbackDataStore.addAuditLog({
      actor_profile_id: req.user.id,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: isVerified ? 'REPORT_VERIFIED' : 'REPORT_REJECTED',
      entity_type: 'INCIDENT',
      entity_id: inc.id,
      metadata: { ref: inc.incident_reference, reason: noteReason }
    });
  } finally {
    if (client) client.release();
  }

  appendIncidentNote(inc.incident_reference, {
    agency: req.user.role === 'SUPER_ADMIN' ? 'SUPER_ADMIN' : 'PNP',
    author: req.user.full_name,
    note: noteReason,
    timestamp: new Date().toISOString()
  });

  if (inc.reporter_user_id) {
    notify({
      userId: inc.reporter_user_id,
      title: `Report #${inc.incident_reference} ${newStatus}`,
      message: isVerified
        ? `Your accident report #${inc.incident_reference} has been verified by authorities.`
        : `Your report #${inc.incident_reference} was marked rejected: ${noteReason}`,
      type: 'status_update',
      relatedId: inc.incident_reference
    }).catch(() => {});
  }

  return res.json({
    message: `Report #${inc.incident_reference} marked as ${newStatus}`,
    report_id: inc.incident_reference,
    status: newStatus
  });
});

router.post('/:id/dispatch', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const idOrRef = String(req.params.id || '').trim();
  const rawAgencies = parseRespondersField(req.body.agencies || req.body.agency || req.body.selected_responders);

  if (rawAgencies.length === 0) {
    return res.status(400).json({ error: 'At least one agency is required to dispatch' });
  }

  const normalizedAgencies = Array.from(new Set(rawAgencies.map(normalizeAgencyTeamType)));
  let inc = null;
  let client;

  try {
    client = await db.pool.connect();
    await client.query('BEGIN');

    const lookup = await client.query(
      `SELECT id, incident_reference, incident_type, landmark_address, reporter_user_id, current_status
       FROM incidents
       WHERE incident_reference = $1 OR id::text = $1
       FOR UPDATE`,
      [idOrRef]
    );
    if (lookup.rows.length === 0) {
      await client.query('ROLLBACK');
      return res.status(404).json({ error: 'Accident report not found' });
    }
    inc = lookup.rows[0];
    if (inc.current_status === 'REJECTED') {
      await client.query('ROLLBACK');
      return res.status(400).json({ error: 'Cannot dispatch a rejected report' });
    }

    const primaryTeamRes = await client.query(
      `SELECT id FROM responder_teams WHERE team_type = $1 LIMIT 1`,
      [normalizedAgencies[0]]
    );
    if (primaryTeamRes.rows.length > 0) {
      await client.query(
        `UPDATE incident_assignments SET assignment_status = 'REASSIGNED'
         WHERE incident_id = $1 AND assignment_status IN ('DISPATCHED', 'ACCEPTED', 'EN_ROUTE', 'ON_SCENE')`,
        [inc.id]
      );
      await client.query(
        `INSERT INTO incident_assignments (incident_id, responder_team_id, assigned_by, assignment_status) VALUES ($1, $2, $3, 'DISPATCHED')`,
        [inc.id, primaryTeamRes.rows[0].id, req.user.id]
      );
    }

    await client.query(`UPDATE incidents SET current_status = 'ASSIGNED', updated_at = CURRENT_TIMESTAMP WHERE id = $1`, [inc.id]);
    await client.query(
      `INSERT INTO incident_status_history (incident_id, previous_status, new_status, changed_by, change_reason) VALUES ($1, $2, 'ASSIGNED', $3, $4)`,
      [inc.id, inc.current_status, req.user.id, `Dispatched to: ${normalizedAgencies.join(', ')}`]
    );
    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata) VALUES ($1, 'AGENCY_ASSIGNED', 'INCIDENT', $2, $3)`,
      [req.user.id, inc.id, JSON.stringify({ ref: inc.incident_reference, agencies: normalizedAgencies })]
    );
    await client.query('COMMIT');
  } catch (error) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Reports] Dispatch update failed:', error.message);
      return res.status(503).json({ error: 'Report dispatch is temporarily unavailable' });
    }
    const existing = fallbackDataStore.findIncident(idOrRef);
    if (!existing) return res.status(404).json({ error: 'Accident report not found' });
    if (existing.current_status === 'REJECTED') return res.status(400).json({ error: 'Cannot dispatch a rejected report' });
    inc = fallbackDataStore.updateIncident(idOrRef, {
      current_status: 'ASSIGNED',
      assignment_status: 'DISPATCHED',
      assigned_agencies: Array.from(new Set([...(existing.assigned_agencies || []), ...normalizedAgencies]))
    });
    fallbackDataStore.addAuditLog({
      actor_profile_id: req.user.id,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: 'AGENCY_ASSIGNED',
      entity_type: 'INCIDENT',
      entity_id: inc.id,
      metadata: { ref: inc.incident_reference, agencies: normalizedAgencies }
    });
  } finally {
    if (client) client.release();
  }

  setIncidentExtraMeta(inc.incident_reference, { assigned_agencies: normalizedAgencies });

  for (const ag of normalizedAgencies) {
    notify({
      targetAgency: ag,
      title: `Emergency Dispatch #${inc.incident_reference}`,
      message: `${(inc.incident_type || 'ROAD_ACCIDENT').replace(/_/g, ' ')} at ${inc.landmark_address || 'Valencia City'}`,
      type: 'dispatch',
      relatedId: inc.incident_reference
    }).catch(() => {});
  }

  if (inc.reporter_user_id) {
    notify({
      userId: inc.reporter_user_id,
      title: `Responders Dispatched (#${inc.incident_reference})`,
      message: `Assigned agencies (${normalizedAgencies.join(', ')}) have been dispatched to your location.`,
      type: 'status_update',
      relatedId: inc.incident_reference
    }).catch(() => {});
  }

  return res.json({
    message: `Report #${inc.incident_reference} dispatched to ${normalizedAgencies.join(', ')}`,
    report_id: inc.incident_reference,
    assigned_agencies: normalizedAgencies,
    status: 'ASSIGNED'
  });
});

router.get('/:ref/responder-location', authenticateToken, async (req, res) => {
  const ref = (req.params.ref || '').trim();
  if (!ref) return res.status(400).json({ error: 'Incident reference is required' });

  let incident = null;
  let databaseAvailable = true;
  try {
    const result = await db.query(
      `SELECT id, incident_reference, reporter_user_id, current_status
       FROM incidents WHERE incident_reference = $1 LIMIT 1`,
      [ref]
    );
    incident = result.rows[0] || null;
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Location] PostgreSQL incident lookup failed:', error.message);
      return res.status(503).json({ error: 'Responder location service is temporarily unavailable' });
    }
    databaseAvailable = false;
    console.warn('[ARMS Location] PostgreSQL lookup failed; checking fallback incident data:', error.message);
    incident = fallbackDataStore.findIncident(ref);
  }

  if (!incident) return res.status(404).json({ error: 'Incident not found' });

  const extra = getIncidentExtraMeta(ref);
  const role = req.user.role;
  let authorized = role === 'SUPER_ADMIN';
  if (role === 'CITIZEN') {
    authorized = String(incident.reporter_user_id || '') === String(req.user.id);
  } else if (role === 'RESPONDER') {
    let memberships = [];
    if (databaseAvailable) {
      try {
        const membershipResult = await db.query(
          `SELECT t.team_type, a.assignment_status, a.assigned_member_id
           FROM responder_memberships m
           JOIN responder_teams t ON t.id = m.responder_team_id
           LEFT JOIN incident_assignments a
             ON a.responder_team_id = m.responder_team_id AND a.incident_id = $2
           WHERE m.responder_profile_id = $1 AND m.is_active = TRUE`,
          [req.user.id, incident.id]
        );
        memberships = membershipResult.rows;
      } catch (error) {
        if (process.env.NODE_ENV === 'production') {
          console.error('[ARMS Location] PostgreSQL membership lookup failed:', error.message);
          return res.status(503).json({ error: 'Responder location service is temporarily unavailable' });
        }
        console.warn('[ARMS Location] PostgreSQL membership lookup failed:', error.message);
        databaseAvailable = false;
      }
    }

    const assignedAgencies = [
      ...(Array.isArray(incident.assigned_agencies) ? incident.assigned_agencies : []),
      ...(Array.isArray(extra.assigned_agencies) ? extra.assigned_agencies : [])
    ].map((agency) => String(agency).toUpperCase());
    const assignedMembers = extra.assigned_members_by_agency || {};
    const membershipsToCheck = databaseAvailable
      ? memberships
      : [{ team_type: req.user.agency_type || '', assignment_status: null, assigned_member_id: null }];
    authorized = membershipsToCheck.some((membership) => {
      const agencyType = String(membership.team_type || '').toUpperCase();
      const assignmentStatus = String(membership.assignment_status || '').toUpperCase();
      const isAssigned = assignedAgencies.includes(agencyType) || Boolean(assignmentStatus);
      if (!isAssigned || (assignmentStatus && !ACTIVE_RESPONDER_ASSIGNMENT_STATUSES.has(assignmentStatus))) {
        return false;
      }

      const agencyAssignment = assignedMembers[agencyType];
      const assignedMemberId = membership.assigned_member_id
        || (agencyAssignment ? agencyAssignment.id : null)
        || (assignedAgencies.length === 1 ? extra.assigned_member_id : null);
      return !assignedMemberId
        || String(assignedMemberId) === String(req.user.id)
        || String(req.user.responder_rank || '').toUpperCase() === 'HEAD';
    });
  }

  if (!authorized) return res.status(403).json({ error: 'You are not authorized to view this responder location' });
  if (['RESOLVED', 'REJECTED', 'CANCELLED'].includes(String(incident.current_status || '').toUpperCase())) {
    return res.json({ incident_reference: ref, live: false });
  }

  if (databaseAvailable) {
    try {
      const result = await db.query(
        `SELECT incident_reference, agency_type, latitude, longitude, updated_at
         FROM responder_live_locations WHERE incident_reference = $1 LIMIT 1`,
        [ref]
      );
      if (result.rows.length > 0) {
        const row = result.rows[0];
        return res.json({
          incident_reference: row.incident_reference,
          live: true,
          latitude: parseFloat(row.latitude),
          longitude: parseFloat(row.longitude),
          agency_type: row.agency_type,
          updated_at: row.updated_at
        });
      }
    } catch (error) {
      if (process.env.NODE_ENV === 'production') {
        console.error('[ARMS Location] PostgreSQL live-location lookup failed:', error.message);
        return res.status(503).json({ error: 'Responder location service is temporarily unavailable' });
      }
      console.warn('[ARMS Location] PostgreSQL live-location lookup failed:', error.message);
    }
  }

  const fallbackLocation = fallbackDataStore.getLiveLocation(ref);
  if (fallbackLocation) return res.json({ ...fallbackLocation, live: true });
  return res.json({ incident_reference: ref, live: false });
});

module.exports = router;
