const express = require('express');
const db = require('../config/db');
const { authenticateToken, requireRole } = require('../middleware/auth');
const { getNotificationsForUser, markNotificationRead, notify, registerFcmToken } = require('../services/fcmService');

const router = express.Router();

/**
 * GET /api/notifications
 * List own notifications & emergency broadcasts (All roles — Section 15).
 */
router.get('/', authenticateToken, async (req, res) => {
  try {
    let agencyType = req.user.agency_type || null;
    if (req.user.role === 'RESPONDER') {
      try {
        const m = await db.query(
          `SELECT t.team_type FROM responder_memberships rm
           JOIN responder_teams t ON rm.responder_team_id = t.id
           WHERE rm.responder_profile_id = $1 AND rm.is_active = TRUE LIMIT 1`,
          [req.user.id]
        );
        if (m.rows.length > 0) {
          agencyType = m.rows[0].team_type;
        }
      } catch (_) {}
    }

    const notifications = getNotificationsForUser(
      req.user.id,
      req.user.role,
      agencyType,
      req.user.responder_rank,
      req.user.email
    );
    return res.json({
      total: notifications.length,
      notifications
    });
  } catch (err) {
    console.error('[ARMS Notifications] List Error:', err);
    return res.status(500).json({ error: 'Failed to retrieve notifications' });
  }
});

/**
 * PATCH /api/notifications/:id/read
 * Mark a notification as read.
 */
router.patch('/:id/read', authenticateToken, (req, res) => {
  markNotificationRead(req.params.id, req.user.id);
  return res.json({ message: 'Notification marked as read' });
});

/**
 * POST /api/notifications/fcm-token
 * Register or refresh device FCM token.
 */
router.post('/fcm-token', authenticateToken, (req, res) => {
  const { fcm_token, agency_type } = req.body;
  if (!fcm_token) {
    return res.status(400).json({ error: 'fcm_token is required' });
  }
  registerFcmToken(req.user.id, fcm_token, req.user.role, agency_type || req.user.agency_type || null, req.user.responder_rank || null);
  return res.json({ message: 'FCM token saved' });
});

/**
 * POST /api/notifications/broadcast
 * Send a city-wide or agency emergency push broadcast (Super Admin only — Section 10 & 17).
 */
router.post('/broadcast', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const { title, message, target_agency, target_role } = req.body;
  if (!title || !message) {
    return res.status(400).json({ error: 'title and message are required for emergency broadcast' });
  }

  try {
    const sent = await notify({
      userId: null,
      targetRole: target_role || null,
      targetAgency: target_agency || null,
      title: String(title).trim(),
      message: String(message).trim(),
      type: 'broadcast',
      relatedId: null
    });

    await db.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata)
       VALUES ($1, 'EMERGENCY_BROADCAST_SENT', 'NOTIFICATION', NULL, $2)`,
      [req.user.id, JSON.stringify({ title, message, target_agency: target_agency || 'ALL' })]
    ).catch(() => {});

    return res.status(201).json({
      message: 'Emergency broadcast sent successfully',
      notification: sent
    });
  } catch (err) {
    console.error('[ARMS Notifications] Broadcast Error:', err);
    return res.status(500).json({ error: 'Failed to send broadcast alert' });
  }
});

module.exports = router;
