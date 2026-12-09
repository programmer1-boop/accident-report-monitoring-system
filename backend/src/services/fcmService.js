const fs = require('fs');
const path = require('path');

/**
 * Firebase Cloud Messaging (FCM) + Application Notification Service.
 * Uses `firebase-admin` when FIREBASE_SERVICE_ACCOUNT_PATH or FIREBASE_SERVICE_ACCOUNT_JSON is provided.
 * Maintains an application-side notification store & FCM token registry without modifying the PostgreSQL schema.
 */
let firebaseAdmin = null;
let fcmInitialized = false;

function initFirebaseIfConfigured() {
  if (fcmInitialized) return;
  fcmInitialized = true;
  try {
    const admin = require('firebase-admin');
    const serviceAccountJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
    const serviceAccountPath = process.env.FIREBASE_SERVICE_ACCOUNT_PATH;

    let credential = null;
    if (serviceAccountJson) {
      credential = admin.credential.cert(JSON.parse(serviceAccountJson));
    } else if (serviceAccountPath) {
      const resolved = path.isAbsolute(serviceAccountPath)
        ? serviceAccountPath
        : path.join(__dirname, '..', '..', serviceAccountPath);
      if (fs.existsSync(resolved)) {
        credential = admin.credential.cert(require(resolved));
      }
    }

    if (credential) {
      if (!admin.apps.length) {
        admin.initializeApp({ credential });
      }
      firebaseAdmin = admin;
      console.log('[ARMS FCM] Firebase Admin SDK initialized for push notifications.');
    } else {
      console.log('[ARMS FCM] Running in local/API notification mode (set FIREBASE_SERVICE_ACCOUNT_PATH in .env to enable live FCM push).');
    }
  } catch (err) {
    console.log('[ARMS FCM] firebase-admin not active yet (' + err.message + '). In-app notifications remain active.');
  }
}

initFirebaseIfConfigured();

// Runtime stores (persisted to a lightweight local JSON cache file, NOT modifying PostgreSQL)
const runtimeCacheFile = path.join(__dirname, '..', '..', 'uploads', '.arms_runtime_meta.json');

function loadRuntimeData() {
  try {
    if (fs.existsSync(runtimeCacheFile)) {
      return JSON.parse(fs.readFileSync(runtimeCacheFile, 'utf8'));
    }
  } catch (_) {}
  return {
    fcmTokensByUser: {},     // userId -> { token, role, agency, updatedAt }
    userExtraMeta: {},       // userId -> { address, profile_image }
    incidentExtraMeta: {},   // incidentRef -> { barangay, number_of_vehicles, number_of_people, number_of_injured, image_urls, assigned_agencies, referred_to, referred_from, notes: [] }
    notifications: [],       // { notification_id, user_id, target_role, target_agency, title, message, type, related_id, is_read_by: [], created_at }
    nextNotificationId: 1
  };
}

const state = loadRuntimeData();

function persistRuntimeData() {
  try {
    const dir = path.dirname(runtimeCacheFile);
    if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(runtimeCacheFile, JSON.stringify(state, null, 2), 'utf8');
  } catch (_) {}
}

function registerFcmToken(userId, token, role, agency, responderRank) {
  if (!userId || !token) return;
  state.fcmTokensByUser[userId] = {
    token: String(token).trim(),
    role: role || 'CITIZEN',
    agency: agency || null,
    responderRank: responderRank || null,
    updatedAt: new Date().toISOString()
  };
  persistRuntimeData();
}

function setUserExtraMeta(userId, meta) {
  if (!userId || !meta) return;
  state.userExtraMeta[userId] = {
    ...(state.userExtraMeta[userId] || {}),
    ...meta
  };
  persistRuntimeData();
}

function getUserExtraMeta(userId) {
  return (userId && state.userExtraMeta[userId]) ? state.userExtraMeta[userId] : {};
}

function setIncidentExtraMeta(incidentRef, meta) {
  if (!incidentRef || !meta) return;
  const existing = state.incidentExtraMeta[incidentRef] || { notes: [], image_urls: [], assigned_agencies: [] };
  const merged = { ...existing, ...meta };
  if (Array.isArray(meta.image_urls)) {
    merged.image_urls = Array.from(new Set([...(existing.image_urls || []), ...meta.image_urls]));
  }
  if (Array.isArray(meta.assigned_agencies)) {
    merged.assigned_agencies = Array.from(new Set([...(existing.assigned_agencies || []), ...meta.assigned_agencies]));
  }
  state.incidentExtraMeta[incidentRef] = merged;
  persistRuntimeData();
}

function appendIncidentNote(incidentRef, noteEntry) {
  if (!incidentRef || !noteEntry) return;
  const existing = state.incidentExtraMeta[incidentRef] || { notes: [], image_urls: [], assigned_agencies: [] };
  existing.notes = existing.notes || [];
  existing.notes.unshift(noteEntry);
  state.incidentExtraMeta[incidentRef] = existing;
  persistRuntimeData();
}

function getIncidentExtraMeta(incidentRef) {
  return (incidentRef && state.incidentExtraMeta[incidentRef]) ? state.incidentExtraMeta[incidentRef] : {};
}

async function sendPushToTokens(tokens, title, message, dataPayload = {}) {
  if (!firebaseAdmin || !Array.isArray(tokens) || tokens.length === 0) return;
  const uniqueTokens = Array.from(new Set(tokens.filter(Boolean)));
  if (uniqueTokens.length === 0) return;

  try {
    await firebaseAdmin.messaging().sendEachForMulticast({
      tokens: uniqueTokens,
      notification: { title, body: message },
      data: Object.fromEntries(
        Object.entries(dataPayload).map(([k, v]) => [k, String(v ?? '')])
      )
    });
  } catch (err) {
    console.error('[ARMS FCM] Multicast send warning:', err.message);
  }
}

/**
 * Create an in-app notification and dispatch via FCM to matching devices.
 */
async function notify({
  userId = null,
  targetRole = null,
  targetAgency = null,
  title,
  message,
  type = 'status_update',
  relatedId = null
}) {
  const notif = {
    notification_id: state.nextNotificationId++,
    user_id: userId,
    target_role: targetRole ? String(targetRole).toUpperCase() : null,
    target_agency: targetAgency ? String(targetAgency).toUpperCase() : null,
    title: title || 'ARMS Alert',
    message: message || '',
    type,
    related_id: relatedId || null,
    is_read_by: [],
    created_at: new Date().toISOString()
  };

  state.notifications.unshift(notif);
  if (state.notifications.length > 500) {
    state.notifications.length = 500;
  }
  persistRuntimeData();

  // Resolve target FCM tokens
  const tokens = [];
  for (const [uid, entry] of Object.entries(state.fcmTokensByUser)) {
    if (!entry || !entry.token) continue;
    if (userId && uid === String(userId)) {
      tokens.push(entry.token);
      continue;
    }
    if (!userId && !targetRole && !targetAgency) {
      // Broadcast to everyone
      tokens.push(entry.token);
      continue;
    }
    if (targetAgency && entry.agency && entry.agency.toUpperCase().includes(targetAgency.toUpperCase())) {
      const rank = String(entry.responderRank || '').toUpperCase();
      if (rank === 'MEMBER' && relatedId) {
        const extra = getIncidentExtraMeta(relatedId);
        const map = extra.assigned_members_by_agency || {};
        const agencyKey = String(targetAgency).toUpperCase();
        const assigned = map[agencyKey];
        if (!assigned || String(assigned.id || '') !== String(uid)) {
          continue;
        }
      }
      tokens.push(entry.token);
      continue;
    }
    if (targetRole && entry.role && entry.role.toUpperCase() === targetRole.toUpperCase()) {
      tokens.push(entry.token);
    }
  }

  await sendPushToTokens(tokens, notif.title, notif.message, {
    type: notif.type,
    related_id: notif.related_id || '',
    notification_id: String(notif.notification_id)
  });

  return notif;
}

function getNotificationsForUser(userId, role, agency, responderRank, userEmail) {
  const uid = String(userId || '');
  const uRole = String(role || '').toUpperCase();
  const uAgency = String(agency || '').toUpperCase();
  const uRank = String(responderRank || '').toUpperCase();
  const uEmail = String(userEmail || '').trim().toLowerCase();
  const isResponderMember = uRole === 'RESPONDER' && uRank === 'MEMBER';

  return state.notifications
    .filter((n) => {
      if (n.type === 'broadcast' && !n.user_id && !n.target_role && !n.target_agency) return true;
      if (n.user_id && String(n.user_id) === uid) return true;
      if (n.target_agency && uAgency && (uAgency.includes(n.target_agency) || n.target_agency.includes(uAgency))) {
        if (isResponderMember && n.related_id) {
          const extra = getIncidentExtraMeta(n.related_id);
          const map = extra.assigned_members_by_agency || {};
          const assigned = map[uAgency] || map[String(n.target_agency).toUpperCase()]
            || (Object.keys(map).length === 0 && (extra.assigned_member_id || extra.assigned_member_email)
              ? { id: extra.assigned_member_id, email: extra.assigned_member_email }
              : null);
          if (!assigned) return false;
          const idMatch = assigned.id && String(assigned.id) === uid;
          const emailMatch = assigned.email && uEmail && String(assigned.email).trim().toLowerCase() === uEmail;
          return Boolean(idMatch || emailMatch);
        }
        return true;
      }
      if (n.target_role && uRole === n.target_role && !n.target_agency) {
        if (isResponderMember && n.related_id) return false;
        return true;
      }
      return false;
    })
    .slice(0, 50)
    .map((n) => ({
      notification_id: n.notification_id,
      title: n.title,
      message: n.message,
      type: n.type,
      related_id: n.related_id,
      is_read: Array.isArray(n.is_read_by) && n.is_read_by.includes(uid),
      created_at: n.created_at
    }));
}

function markNotificationRead(notificationId, userId) {
  const idNum = parseInt(notificationId, 10);
  const uid = String(userId || '');
  const found = state.notifications.find((n) => n.notification_id === idNum);
  if (!found) return false;
  found.is_read_by = found.is_read_by || [];
  if (!found.is_read_by.includes(uid)) {
    found.is_read_by.push(uid);
    persistRuntimeData();
  }
  return true;
}

module.exports = {
  registerFcmToken,
  setUserExtraMeta,
  getUserExtraMeta,
  setIncidentExtraMeta,
  appendIncidentNote,
  getIncidentExtraMeta,
  notify,
  getNotificationsForUser,
  markNotificationRead
};
