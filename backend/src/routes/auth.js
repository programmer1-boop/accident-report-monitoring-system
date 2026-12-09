const express = require('express');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const db = require('../config/db');
const { JWT_SECRET, authenticateToken, inferResponderRank } = require('../middleware/auth');
const { registerFcmToken, setUserExtraMeta, getUserExtraMeta } = require('../services/fcmService');
const fallbackAuthStore = require('../services/fallbackAuthStore');

const router = express.Router();
const JWT_EXPIRES_IN = process.env.JWT_EXPIRES_IN || '7d';

function mapTeamTypeToAgencyRole(teamType) {
  const t = String(teamType || '').toUpperCase();
  if (t === 'PNP') return { agencyType: 'PNP', roleAlias: 'pnp' };
  if (t === 'RED_CROSS') return { agencyType: 'RED_CROSS', roleAlias: 'red_cross' };
  if (t === 'BFP' || t === 'FIRE_STATION') return { agencyType: 'BFP', roleAlias: 'fire_station' };
  if (t === 'MEDICAL_EMS' || t === 'MEDICAL' || t === 'MEDICAL_CENTER') return { agencyType: 'MEDICAL_EMS', roleAlias: 'medical_center' };
  return { agencyType: t || 'RED_CROSS', roleAlias: (t || 'red_cross').toLowerCase() };
}

/**
 * POST /api/auth/register
 * Public registration strictly for Citizen / Resident accounts only.
 */
router.post('/register', async (req, res) => {
  const fullName = req.body.full_name || req.body.fullName || req.body.name;
  const userEmail = req.body.email || req.body.emailAddress;
  const userPhone = req.body.phone_number || req.body.phoneNumber || req.body.phone;
  const userAddress = req.body.address || '';
  const userPassword = req.body.password;
  const fcmToken = req.body.fcm_token;

  if (!fullName || typeof fullName !== 'string' || !fullName.trim()) {
    return res.status(400).json({ error: 'Full name is required' });
  }

  if (!userEmail || typeof userEmail !== 'string' || !userEmail.trim() || !userEmail.includes('@')) {
    return res.status(400).json({ error: 'Valid email address is required' });
  }

  if (!userPassword || userPassword.length < 6) {
    return res.status(400).json({ error: 'Password must be at least 6 characters long' });
  }

  const normalizedEmail = userEmail.trim().toLowerCase();
  const normalizedPhone = userPhone ? String(userPhone).trim() : null;
  const normalizedAddress = userAddress ? String(userAddress).trim() : '';
  const passwordHash = await bcrypt.hash(userPassword, 12);

  try {
    const existingCheck = await db.query(
      `SELECT id FROM profiles WHERE LOWER(email) = LOWER($1) OR (phone_number = $2 AND phone_number IS NOT NULL)`,
      [normalizedEmail, normalizedPhone]
    );

    if (existingCheck.rows.length > 0) {
      return res.status(409).json({ error: 'An account with this email address or mobile number already exists.' });
    }

    const client = await db.pool.connect();
    try {
      await client.query('BEGIN');

      const profileResult = await client.query(
        `INSERT INTO profiles (full_name, email, phone_number, address, role, account_status)
         VALUES ($1, $2, $3, $4, 'CITIZEN', 'ACTIVE')
         RETURNING id, full_name, email, phone_number, address, role, account_status, created_at`,
        [fullName.trim(), normalizedEmail, normalizedPhone, normalizedAddress || null]
      );

      const newProfile = profileResult.rows[0];

      await client.query(
        `INSERT INTO user_credentials (user_id, password_hash) VALUES ($1, $2)`,
        [newProfile.id, passwordHash]
      );

      await client.query(
        `INSERT INTO audit_logs (actor_profile_id, action, entity_type, entity_id, metadata)
         VALUES ($1, 'CITIZEN_REGISTERED', 'PROFILE', $1, $2)`,
        [newProfile.id, JSON.stringify({ email: normalizedEmail, phone: normalizedPhone, address: normalizedAddress })]
      );

      await client.query('COMMIT');

      if (normalizedAddress) setUserExtraMeta(newProfile.id, { address: normalizedAddress });
      if (fcmToken) registerFcmToken(newProfile.id, fcmToken, 'CITIZEN', null);

      const token = jwt.sign(
        { id: newProfile.id, role: newProfile.role, role_alias: 'citizen' },
        JWT_SECRET,
        { expiresIn: JWT_EXPIRES_IN }
      );

      return res.status(201).json({
        message: 'Registration successful',
        token,
        user: { ...newProfile, address: normalizedAddress, role_alias: 'citizen' }
      });
    } catch (txErr) {
      await client.query('ROLLBACK');
      throw txErr;
    } finally {
      client.release();
    }
  } catch (err) {
    if (err.code === '23505') {
      return res.status(409).json({ error: 'An account with this email address or mobile number already exists.' });
    }

    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Auth] Citizen registration failed:', err.message);
      return res.status(503).json({ error: 'Registration service is temporarily unavailable' });
    }

    // Fallback when PostgreSQL is not yet running/configured
    if (fallbackAuthStore.findByLogin(normalizedEmail) || (normalizedPhone && fallbackAuthStore.findByLogin(normalizedPhone))) {
      return res.status(409).json({ error: 'An account with this email address or mobile number already exists.' });
    }
    const created = fallbackAuthStore.createUser({
      full_name: fullName.trim(),
      email: normalizedEmail,
      phone_number: normalizedPhone,
      address: normalizedAddress,
      role: 'CITIZEN',
      agency_type: 'CITIZEN',
      agency: null,
      password_hash: passwordHash
    });
    if (fcmToken) registerFcmToken(created.id, fcmToken, 'CITIZEN', null);
    const token = jwt.sign({ id: created.id, role: 'CITIZEN', role_alias: 'citizen' }, JWT_SECRET, { expiresIn: JWT_EXPIRES_IN });
    return res.status(201).json({
      message: 'Registration successful',
      token,
      user: {
        id: created.id,
        full_name: created.full_name,
        email: created.email,
        phone_number: created.phone_number,
        address: created.address,
        role: 'CITIZEN',
        role_alias: 'citizen',
        account_status: 'ACTIVE'
      }
    });
  }
});

/**
 * POST /api/auth/login
 * Citizen / Resident login ONLY (rejects Responder and Super Admin accounts per Section 4.1).
 */
router.post('/login', async (req, res) => {
  const { email, password, fcm_token } = req.body;

  if (!email || !password) {
    return res.status(400).json({ error: 'Email/Phone and password are required' });
  }

  const loginInput = email.trim();
  const normalizedEmail = loginInput.toLowerCase();

  let user = null;
  try {
    const userResult = await db.query(
      `SELECT p.id, p.full_name, p.email, p.phone_number, p.address, p.avatar_url, p.role, p.account_status, c.password_hash
       FROM profiles p
       JOIN user_credentials c ON p.id = c.user_id
       WHERE LOWER(p.email) = LOWER($1) OR p.phone_number = $2`,
      [normalizedEmail, loginInput]
    );
    if (userResult.rows.length > 0) {
      user = userResult.rows[0];
    }
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Auth] Citizen login database lookup failed:', error.message);
      return res.status(503).json({ error: 'Authentication service is temporarily unavailable' });
    }
    user = fallbackAuthStore.findByLogin(loginInput);
  }

  if (!user && process.env.NODE_ENV === 'production') {
    return res.status(401).json({ error: 'Invalid email/phone or password' });
  }

  if (!user) {
    return res.status(401).json({ error: 'Invalid email/phone or password' });
  }

  const isPasswordValid = await bcrypt.compare(password, user.password_hash);
  if (!isPasswordValid) {
    return res.status(401).json({ error: 'Invalid email/phone or password' });
  }

  if (user.account_status !== 'ACTIVE') {
    return res.status(403).json({ error: 'Account is suspended or deactivated. Contact ARMS administrator.' });
  }

  if (String(user.role).toUpperCase() !== 'CITIZEN') {
    return res.status(403).json({
      error: 'Responder and Administrator accounts cannot sign in here. Please use the Emergency Responder Portal.'
    });
  }

  if (fcm_token) {
    registerFcmToken(user.id, fcm_token, 'CITIZEN', null);
  }

  const extra = getUserExtraMeta(user.id);
  const token = jwt.sign(
    { id: user.id, role: user.role, role_alias: 'citizen' },
    JWT_SECRET,
    { expiresIn: JWT_EXPIRES_IN }
  );

  return res.json({
    message: 'Citizen login successful',
    token,
    user: {
      id: user.id,
      full_name: user.full_name,
      email: user.email,
      phone_number: user.phone_number,
      address: user.address || extra.address || '',
      avatar_url: user.avatar_url || extra.avatar_url || null,
      role: user.role,
      role_alias: 'citizen',
      account_status: user.account_status,
      agency_type: 'CITIZEN'
    }
  });
});

/**
 * POST /api/auth/responder/login
 * Emergency Responder & Super Admin login ONLY (rejects Citizen accounts per Section 4.2).
 */
router.post('/responder/login', async (req, res) => {
  const { email, password, fcm_token } = req.body;

  if (!email || !password) {
    return res.status(400).json({ error: 'Agency email/ID and password are required' });
  }

  const loginInput = email.trim();
  const normalizedEmail = loginInput.toLowerCase();

  let user = null;
  let usedFallback = false;
  try {
    const userResult = await db.query(
      `SELECT p.id, p.full_name, p.email, p.phone_number, p.address, p.avatar_url, p.role, p.responder_rank, p.account_status, c.password_hash
       FROM profiles p
       JOIN user_credentials c ON p.id = c.user_id
       WHERE LOWER(p.email) = LOWER($1) OR p.phone_number = $2`,
      [normalizedEmail, loginInput]
    );
    if (userResult.rows.length > 0) {
      user = userResult.rows[0];
    } else if (process.env.NODE_ENV !== 'production') {
      const fb = fallbackAuthStore.findByLogin(loginInput);
      if (fb) {
        user = fb;
        usedFallback = true;
      }
    }
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Auth] Responder login database lookup failed:', error.message);
      return res.status(503).json({ error: 'Authentication service is temporarily unavailable' });
    }
    user = fallbackAuthStore.findByLogin(loginInput);
    usedFallback = true;
  }

  if (!user && process.env.NODE_ENV === 'production') {
    return res.status(401).json({ error: 'Invalid agency email/ID or password' });
  }

  if (!user) {
    return res.status(401).json({ error: 'Invalid responder credentials' });
  }

  const isPasswordValid = await bcrypt.compare(password, user.password_hash);
  if (!isPasswordValid) {
    return res.status(401).json({ error: 'Invalid responder credentials' });
  }

  if (user.account_status !== 'ACTIVE') {
    return res.status(403).json({ error: 'Responder account is pending or deactivated. Contact Super Admin.' });
  }

  if (String(user.role).toUpperCase() === 'CITIZEN') {
    return res.status(403).json({
      error: 'Citizen accounts are not authorized on the Emergency Responder portal. Please use Citizen Login.'
    });
  }

  let agencyType = user.agency_type || (user.role === 'SUPER_ADMIN' ? 'SUPER_ADMIN' : 'RED_CROSS');
  let agencyName = user.agency || (user.role === 'SUPER_ADMIN' ? 'ARMS System Administration' : 'Emergency Responder Agency');
  let roleAlias = user.role === 'SUPER_ADMIN' ? 'super_admin' : mapTeamTypeToAgencyRole(agencyType).roleAlias;

  if (!usedFallback && user.role === 'RESPONDER') {
    try {
      const memb = await db.query(
        `SELECT t.team_type, t.team_name
         FROM responder_memberships m
         JOIN responder_teams t ON m.responder_team_id = t.id
         WHERE m.responder_profile_id = $1 AND m.is_active = TRUE
         LIMIT 1`,
        [user.id]
      );
      if (memb.rows.length > 0) {
        const mapped = mapTeamTypeToAgencyRole(memb.rows[0].team_type);
        agencyType = mapped.agencyType;
        roleAlias = mapped.roleAlias;
        agencyName = memb.rows[0].team_name;
      }
    } catch (_) {}
  }

  if (fcm_token) {
    registerFcmToken(user.id, fcm_token, user.role, agencyType);
  }

  const extra = getUserExtraMeta(user.id);
  const responderRank = user.role === 'RESPONDER' ? inferResponderRank(user, extra) : null;

  const token = jwt.sign(
    { id: user.id, role: user.role, agency_type: agencyType, role_alias: roleAlias, responder_rank: responderRank },
    JWT_SECRET,
    { expiresIn: JWT_EXPIRES_IN }
  );

  return res.json({
    message: 'Responder login successful',
    token,
    user: {
      id: user.id,
      full_name: user.full_name,
      email: user.email,
      phone_number: user.phone_number,
      address: user.address || extra.address || '',
      avatar_url: user.avatar_url || extra.avatar_url || null,
      role: user.role,
      responder_rank: responderRank,
      is_agency_head: responderRank === 'HEAD',
      role_alias: roleAlias,
      account_status: user.account_status,
      agency_type: agencyType,
      agency: agencyName
    }
  });
});

router.post('/avatar', authenticateToken, async (req, res) => {
  const { avatar_url } = req.body;
  const userId = req.user.id;
  if (!avatar_url || typeof avatar_url !== 'string') {
    return res.status(400).json({ error: 'Valid avatar data is required' });
  }
  setUserExtraMeta(userId, { avatar_url });
  fallbackAuthStore.updateProfile(userId, { avatar_url });
  await db.query(
    `UPDATE profiles SET avatar_url = $1, updated_at = CURRENT_TIMESTAMP WHERE id = $2`,
    [avatar_url, userId]
  ).catch(() => {});
  return res.json({ message: 'Profile picture saved successfully', avatar_url });
});

router.post('/forgot-password', async (req, res) => {
  if (process.env.NODE_ENV === 'production') {
    return res.status(503).json({ error: 'Password recovery is not configured. Contact the system administrator.' });
  }

  const identifier = req.body.email || req.body.username;
  if (!identifier || typeof identifier !== 'string' || !identifier.trim()) {
    return res.status(400).json({ error: 'Email or username is required' });
  }

  const normalized = identifier.trim().toLowerCase();
  let targetId = null;
  try {
    const userRes = await db.query(
      `SELECT id FROM profiles WHERE LOWER(email) = $1 OR LOWER(email) = $2 LIMIT 1`,
      [normalized, `${normalized}@arms.gov.ph`]
    );
    if (userRes.rows.length > 0) targetId = userRes.rows[0].id;
  } catch (_) {}

  if (!targetId) {
    const fb = fallbackAuthStore.findByLogin(normalized);
    if (fb) targetId = fb.id;
  }

  let resetTokenPreview = null;
  if (targetId) {
    resetTokenPreview = jwt.sign({ id: targetId, purpose: 'PASSWORD_RESET' }, JWT_SECRET, { expiresIn: '15m' });
  }

  return res.json({
    message: 'If an account matches that email, password reset instructions have been issued.',
    reset_token: process.env.NODE_ENV === 'production' ? undefined : resetTokenPreview
  });
});

router.post('/reset-password', async (req, res) => {
  if (process.env.NODE_ENV === 'production') {
    return res.status(503).json({ error: 'Password recovery is not configured. Contact the system administrator.' });
  }

  const { reset_token, new_password } = req.body;
  if (!reset_token || !new_password || String(new_password).length < 6) {
    return res.status(400).json({ error: 'Valid reset_token and new_password (min 6 chars) are required' });
  }

  try {
    const decoded = jwt.verify(reset_token, JWT_SECRET);
    if (decoded.purpose !== 'PASSWORD_RESET' || !decoded.id) {
      return res.status(400).json({ error: 'Invalid password reset token' });
    }
    const passwordHash = await bcrypt.hash(String(new_password), 12);
    await db.query(
      `UPDATE user_credentials SET password_hash = $1, updated_at = CURRENT_TIMESTAMP WHERE user_id = $2`,
      [passwordHash, decoded.id]
    ).catch(() => {});
    fallbackAuthStore.updatePassword(decoded.id, passwordHash);

    return res.json({ message: 'Password has been reset successfully. You may now sign in.' });
  } catch (err) {
    return res.status(400).json({ error: 'Invalid or expired password reset token' });
  }
});

module.exports = router;
