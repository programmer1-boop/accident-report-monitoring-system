const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

/**
 * Runtime Incident, Dispatch, Guest Token & Audit Store used automatically when PostgreSQL
 * is not yet running/configured, so 100% of REST API endpoints succeed without touching PostgreSQL.
 */
const dataPath = path.join(__dirname, '..', '..', 'uploads', '.arms_runtime_data.json');

function loadData() {
  try {
    if (fs.existsSync(dataPath)) {
      const parsed = JSON.parse(fs.readFileSync(dataPath, 'utf8'));
      if (parsed && Array.isArray(parsed.incidents)) return parsed;
    }
  } catch (_) {}
  return {
    incidents: [],
    liveLocations: {}, // incident_reference -> { incident_reference, agency_type, latitude, longitude, updated_at }
    auditLogs: [],
    teams: [
      { id: '10000000-0000-4000-8000-000000000001', team_name: 'Philippine National Police (PNP) Valencia Station', team_type: 'PNP', is_active: true },
      { id: '10000000-0000-4000-8000-000000000002', team_name: 'Philippine Red Cross - Bukidnon Chapter', team_type: 'RED_CROSS', is_active: true },
      { id: '10000000-0000-4000-8000-000000000003', team_name: 'Valencia City Fire Station (BFP)', team_type: 'BFP', is_active: true },
      { id: '10000000-0000-4000-8000-000000000004', team_name: 'Valencia Medical Center', team_type: 'MEDICAL_EMS', is_active: true }
    ]
  };
}

const store = loadData();

function persist() {
  try {
    const dir = path.dirname(dataPath);
    if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(dataPath, JSON.stringify(store, null, 2), 'utf8');
  } catch (_) {}
}

function addAuditLog({ actor_profile_id = null, actor_name = 'System', actor_role = 'SUPER_ADMIN', action, entity_type = 'INCIDENT', entity_id = null, metadata = {} }) {
  const entry = {
    id: crypto.randomUUID(),
    actor_profile_id,
    actor_name,
    actor_role,
    action,
    entity_type,
    entity_id,
    metadata,
    created_at: new Date().toISOString()
  };
  store.auditLogs.unshift(entry);
  if (store.auditLogs.length > 500) store.auditLogs.length = 500;
  persist();
  return entry;
}

function createIncident({
  incident_reference,
  reporter_user_id = null,
  reporter_name = 'Valencia Citizen',
  incident_type = 'ROAD_ACCIDENT',
  description = null,
  latitude = 7.9064,
  longitude = 125.0942,
  location_accuracy = 5.0,
  landmark_address = 'Valencia City, Bukidnon',
  captured_at = null,
  current_status = 'SUBMITTED',
  assigned_agencies = ['PNP']
}) {
  const now = new Date().toISOString();
  const inc = {
    id: crypto.randomUUID(),
    assignment_id: crypto.randomUUID(),
    assignment_status: 'DISPATCHED',
    incident_reference,
    reporter_user_id,
    reporter_name,
    incident_type,
    description,
    latitude,
    longitude,
    location_accuracy,
    landmark_address,
    captured_at: captured_at ? new Date(captured_at).toISOString() : now,
    submitted_at: now,
    created_at: now,
    updated_at: now,
    current_status,
    assigned_agencies
  };
  store.incidents.unshift(inc);
  persist();
  return inc;
}

function findIncident(idOrRef) {
  const key = String(idOrRef || '').trim();
  return store.incidents.find(
    (i) => i.incident_reference === key || i.id === key || i.assignment_id === key
  ) || null;
}

function updateIncident(idOrRef, patch) {
  const found = findIncident(idOrRef);
  if (!found) return null;
  Object.assign(found, patch, { updated_at: new Date().toISOString() });
  persist();
  return found;
}

function listIncidentsForCitizen(userId) {
  return store.incidents.filter((i) => String(i.reporter_user_id) === String(userId));
}

function listAllIncidents() {
  return store.incidents;
}

function listAuditLogs(page = 1, limit = 20) {
  const offset = (Math.max(page, 1) - 1) * limit;
  return {
    total: store.auditLogs.length,
    logs: store.auditLogs.slice(offset, offset + limit)
  };
}

function saveLiveLocation(ref, responderId, agencyType, lat, lng) {
  store.liveLocations[ref] = {
    incident_reference: ref,
    responder_id: responderId,
    agency_type: agencyType,
    latitude: lat,
    longitude: lng,
    updated_at: new Date().toISOString()
  };
  persist();
  return store.liveLocations[ref];
}

function getLiveLocation(ref) {
  return store.liveLocations[ref] || null;
}

function upsertTeam({ team_name, team_type, description = null, is_active = true }) {
  let existing = store.teams.find((t) => t.team_name.toLowerCase() === String(team_name).toLowerCase());
  if (existing) {
    existing.team_type = team_type;
    existing.description = description;
    existing.is_active = is_active;
  } else {
    existing = {
      id: crypto.randomUUID(),
      team_name,
      team_type,
      description,
      is_active,
      created_at: new Date().toISOString()
    };
    store.teams.push(existing);
  }
  persist();
  return existing;
}

module.exports = {
  addAuditLog,
  createIncident,
  findIncident,
  updateIncident,
  listIncidentsForCitizen,
  listAllIncidents,
  listAuditLogs,
  saveLiveLocation,
  getLiveLocation,
  upsertTeam
};
