const express = require('express');
const bcrypt = require('bcryptjs');
const db = require('../config/db');
const { authenticateToken, requireRole, inferResponderRank } = require('../middleware/auth');
const { registerFcmToken, getUserExtraMeta, setUserExtraMeta } = require('../services/fcmService');
const fallbackAuthStore = require('../services/fallbackAuthStore');
const fallbackDataStore = require('../services/fallbackDataStore');

const router = express.Router();

function resolveTeamTypeFromAgencyInput(roleOrAgency) {
  const s = String(roleOrAgency || '').toUpperCase().trim();
  if (s.includes('PNP') || s.includes('POLICE')) return { teamType: 'PNP', defaultName: 'Philippine National Police (PNP) Valencia Station' };
  if (s.includes('RED_CROSS') || s.includes('REDCROSS') || s.includes('RED CROSS')) return { teamType: 'RED_CROSS', defaultName: 'Philippine Red Cross - Bukidnon Chapter' };
  if (s.includes('BFP') || s.includes('FIRE')) return { teamType: 'BFP', defaultName: 'Valencia City Fire Station (BFP)' };
  if (s.includes('MED') || s.includes('HOSPITAL')) return { teamType: 'MEDICAL_EMS', defaultName: 'Valencia Medical Center' };
  return null;
}

router.get('/me', authenticateToken, async (req, res) => {
  let agency = req.user.agency || null;
  let agencyType = req.user.agency_type || req.user.role;
  if (req.user.role === 'RESPONDER') {
    try {
      const m = await db.query(
        `SELECT t.team_name, t.team_type
         FROM responder_memberships rm
         JOIN responder_teams t ON rm.responder_team_id = t.id
         WHERE rm.responder_profile_id = $1 AND rm.is_active = TRUE
         LIMIT 1`,
        [req.user.id]
      );
      if (m.rows.length > 0) {
        agency = m.rows[0].team_name;
        agencyType = m.rows[0].team_type;
      }
    } catch (_) {}
  }
  const extra = getUserExtraMeta(req.user.id);
  return res.json({
    user: {
      ...req.user,
      address: req.user.address || extra.address || '',
      avatar_url: req.user.avatar_url || extra.avatar_url || null,
      agency,
      agency_type: agencyType
    }
  });
});

router.patch('/me', authenticateToken, async (req, res) => {
  const { full_name, phone, phone_number, address, profile_image } = req.body;
  const userId = req.user.id;
  const nextName = full_name ? String(full_name).trim() : null;
  const nextPhone = (phone_number || phone) ? String(phone_number || phone).trim() : null;
  const nextAddr = address !== undefined ? String(address).trim() : null;
  const nextAvatar = profile_image !== undefined ? String(profile_image).trim() : null;

  if (nextName || nextPhone || nextAddr !== null || nextAvatar !== null) {
    await db.query(
      `UPDATE profiles
       SET full_name = COALESCE($1, full_name),
           phone_number = COALESCE($2, phone_number),
           address = COALESCE($3, address),
           avatar_url = COALESCE($4, avatar_url),
           updated_at = CURRENT_TIMESTAMP
       WHERE id = $5`,
      [nextName, nextPhone, nextAddr, nextAvatar, userId]
    ).catch(() => {});
  }

  fallbackAuthStore.updateProfile(userId, {
    ...(nextName ? { full_name: nextName } : {}),
    ...(nextPhone !== null ? { phone_number: nextPhone } : {}),
    ...(nextAddr !== null ? { address: nextAddr } : {}),
    ...(nextAvatar !== null ? { avatar_url: nextAvatar } : {})
  });

  if (address !== undefined || profile_image !== undefined) {
    setUserExtraMeta(userId, {
      ...(address !== undefined ? { address: String(address).trim() } : {}),
      ...(profile_image !== undefined ? { avatar_url: String(profile_image).trim() } : {})
    });
  }
  return res.json({ message: 'Profile updated successfully' });
});

router.post('/me/password', authenticateToken, async (req, res) => {
  const { current_password, new_password } = req.body;
  if (!current_password || !new_password || String(new_password).length < 6) {
    return res.status(400).json({ error: 'current_password and new_password (min 6 characters) are required' });
  }

  const userId = req.user.id;
  let storedHash = null;
  try {
    const credRes = await db.query('SELECT password_hash FROM user_credentials WHERE user_id = $1', [userId]);
    if (credRes.rows.length > 0) storedHash = credRes.rows[0].password_hash;
  } catch (err) {
    if (process.env.NODE_ENV === 'production') {
      return res.status(503).json({ error: 'Password update is temporarily unavailable' });
    }
  }

  if (!storedHash && process.env.NODE_ENV !== 'production') {
    const fb = fallbackAuthStore.findById(userId);
    if (fb) storedHash = fb.password_hash;
  }

  if (!storedHash || !(await bcrypt.compare(String(current_password), storedHash))) {
    return res.status(401).json({ error: 'Current password is incorrect' });
  }

  const newHash = await bcrypt.hash(String(new_password), 12);
  await db.query(
    'UPDATE user_credentials SET password_hash = $1, updated_at = CURRENT_TIMESTAMP WHERE user_id = $2',
    [newHash, userId]
  ).catch(() => {});
  fallbackAuthStore.updatePassword(userId, newHash);

  return res.json({ message: 'Password updated successfully' });
});

router.post('/fcm-token', authenticateToken, async (req, res) => {
  const { fcm_token, agency_type } = req.body;
  if (!fcm_token || typeof fcm_token !== 'string') {
    return res.status(400).json({ error: 'fcm_token is required' });
  }
  registerFcmToken(req.user.id, fcm_token.trim(), req.user.role, agency_type || req.user.agency_type || null);
  return res.json({ message: 'FCM token registered successfully' });
});

router.get('/', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  try {
    const result = await db.query(
      `SELECT p.id, p.full_name, p.email, p.phone_number, p.role, p.responder_rank, p.account_status, p.created_at,
              t.team_name AS agency, t.team_type AS agency_type
       FROM profiles p
       LEFT JOIN responder_memberships rm ON rm.responder_profile_id = p.id AND rm.is_active = TRUE
       LEFT JOIN responder_teams t ON rm.responder_team_id = t.id
       ORDER BY p.created_at DESC`
    );
    const enriched = result.rows.map((u) => {
      const extra = getUserExtraMeta(u.id);
      return {
        ...u,
        responder_rank: u.role === 'RESPONDER' ? inferResponderRank(u, extra) : null
      };
    });
    return res.json({ users: enriched });
  } catch (err) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Users] User list lookup failed:', err.message);
      return res.status(503).json({ error: 'User list is temporarily unavailable' });
    }
    return res.json({ users: fallbackAuthStore.listAllPublic() });
  }
});

router.post('/', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const { full_name, email, phone, phone_number, password, role, agency, responder_team_id, responder_rank } = req.body;

  if (!full_name || !String(full_name).trim()) {
    return res.status(400).json({ error: 'full_name is required' });
  }
  if (!email || !String(email).includes('@')) {
    return res.status(400).json({ error: 'Valid email is required' });
  }
  if (!password || String(password).length < 6) {
    return res.status(400).json({ error: 'Password must be at least 6 characters' });
  }

  const normalizedEmail = String(email).trim().toLowerCase();
  const normalizedPhone = (phone_number || phone) ? String(phone_number || phone).trim() : null;
  const rawRole = String(role || 'RESPONDER').toUpperCase().trim();

  let dbRole = 'RESPONDER';
  if (rawRole === 'SUPER_ADMIN') dbRole = 'SUPER_ADMIN';

  const normalizedRank = dbRole === 'RESPONDER'
    ? (String(responder_rank || 'HEAD').toUpperCase().trim() === 'MEMBER' ? 'MEMBER' : 'HEAD')
    : null;

  const agencyMapping = resolveTeamTypeFromAgencyInput(agency || role);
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
       VALUES ($1, $2, $3, $4, $5, 'ACTIVE')
       RETURNING id, full_name, email, phone_number, role, responder_rank, account_status, created_at`,
      [String(full_name).trim(), normalizedEmail, normalizedPhone, dbRole, normalizedRank]
    );
    const created = pRes.rows[0];

    await client.query(
      `INSERT INTO user_credentials (user_id, password_hash) VALUES ($1, $2)`,
      [created.id, passwordHash]
    );

    let assignedAgencyName = agency || (agencyMapping ? agencyMapping.defaultName : null);
    if (dbRole === 'RESPONDER') {
      let teamId = responder_team_id || null;
      if (!teamId && agencyMapping) {
        const tLookup = await client.query(
          `SELECT id, team_name FROM responder_teams WHERE team_type = $1 LIMIT 1`,
          [agencyMapping.teamType]
        );
        if (tLookup.rows.length > 0) {
          teamId = tLookup.rows[0].id;
          assignedAgencyName = tLookup.rows[0].team_name;
          await client.query(`UPDATE responder_teams SET is_active = TRUE WHERE id = $1`, [teamId]);
        } else {
          const tIns = await client.query(
            `INSERT INTO responder_teams (team_name, team_type, is_active) VALUES ($1, $2, TRUE) RETURNING id, team_name`,
            [agencyMapping.defaultName, agencyMapping.teamType]
          );
          teamId = tIns.rows[0].id;
          assignedAgencyName = tIns.rows[0].team_name;
        }
      }
      if (teamId) {
        await client.query(
          `INSERT INTO responder_memberships (responder_profile_id, responder_team_id, is_active)
           VALUES ($1, $2, TRUE) ON CONFLICT DO NOTHING`,
          [created.id, teamId]
        );
      }
    }

    await client.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata)
       VALUES ($1, 'RESPONDER_CREATED', 'PROFILE', $2, $3)`,
      [req.user.id, created.id, JSON.stringify({ role: dbRole, agency: assignedAgencyName, email: normalizedEmail })]
    );

    await client.query('COMMIT');
    if (normalizedRank) {
      setUserExtraMeta(created.id, { responder_rank: normalizedRank, agency_type: agencyMapping ? agencyMapping.teamType : dbRole });
    }

    return res.status(201).json({
      message: `Emergency Responder ${normalizedRank || ''} account created successfully`.trim(),
      user: {
        ...created,
        responder_rank: normalizedRank,
        agency: assignedAgencyName,
        agency_type: agencyMapping ? agencyMapping.teamType : dbRole
      }
    });
  } catch (err) {
    if (client) await client.query('ROLLBACK').catch(() => {});
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Users] User creation failed:', err.message);
      return res.status(503).json({ error: 'User creation is temporarily unavailable' });
    }
    if (fallbackAuthStore.findByLogin(normalizedEmail)) {
      return res.status(409).json({ error: 'An account with this email already exists' });
    }
    const assignedAgencyName = agency || (agencyMapping ? agencyMapping.defaultName : 'Emergency Responder');
    const assignedAgencyType = agencyMapping ? agencyMapping.teamType : dbRole;
    const created = fallbackAuthStore.createUser({
      full_name: String(full_name).trim(),
      email: normalizedEmail,
      phone_number: normalizedPhone,
      role: dbRole,
      responder_rank: normalizedRank,
      agency_type: assignedAgencyType,
      agency: assignedAgencyName,
      password_hash: passwordHash
    });
    fallbackDataStore.addAuditLog({
      actor_profile_id: req.user.id,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: 'RESPONDER_CREATED',
      entity_type: 'PROFILE',
      entity_id: created.id,
      metadata: { role: dbRole, agency: assignedAgencyName, email: normalizedEmail }
    });
    const { password_hash: _ph, ...safeUser } = created;
    return res.status(201).json({
      message: 'Emergency Responder account created successfully',
      user: safeUser
    });
  } finally {
    if (client) client.release();
  }
});

router.patch('/:id', authenticateToken, requireRole('SUPER_ADMIN'), async (req, res) => {
  const targetId = req.params.id;
  const rawStatus = String(req.body.account_status || req.body.status || '').toUpperCase().trim();
  const mappedStatus = rawStatus === 'PENDING' ? 'SUSPENDED' : rawStatus;

  if (!['ACTIVE', 'SUSPENDED', 'DEACTIVATED'].includes(mappedStatus)) {
    return res.status(400).json({ error: 'account_status must be ACTIVE, SUSPENDED, or DEACTIVATED' });
  }
  if (targetId === req.user.id && mappedStatus !== 'ACTIVE') {
    return res.status(400).json({ error: 'Cannot deactivate your own Super Admin account' });
  }

  try {
    const result = await db.query(
      `UPDATE profiles SET account_status = $1, updated_at = CURRENT_TIMESTAMP WHERE id = $2 RETURNING id, full_name, email, role, account_status`,
      [mappedStatus, targetId]
    );
    if (result.rows.length === 0) {
      return res.status(404).json({ error: 'User not found' });
    }
    await db.query(
      `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata)
       VALUES ($1, $2, 'PROFILE', $3, $4)`,
      [req.user.id, mappedStatus === 'ACTIVE' ? 'USER_ACTIVATED' : 'USER_DEACTIVATED', targetId, JSON.stringify({ account_status: mappedStatus })]
    ).catch(() => {});

    return res.json({ message: `Account status updated to ${mappedStatus}`, user: result.rows[0] });
  } catch (err) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Users] Account status update failed:', err.message);
      return res.status(503).json({ error: 'Account status service is temporarily unavailable' });
    }
    const updated = fallbackAuthStore.updateStatus(targetId, mappedStatus);
    if (!updated) return res.status(404).json({ error: 'User not found' });
    fallbackDataStore.addAuditLog({
      actor_profile_id: req.user.id,
      actor_name: req.user.full_name,
      actor_role: req.user.role,
      action: mappedStatus === 'ACTIVE' ? 'USER_ACTIVATED' : 'USER_DEACTIVATED',
      entity_type: 'PROFILE',
      entity_id: targetId,
      metadata: { account_status: mappedStatus }
    });
    const { password_hash: _ph, ...safe } = updated;
    return res.json({ message: `Account status updated to ${mappedStatus}`, user: safe });
  }
});

module.exports = router;
