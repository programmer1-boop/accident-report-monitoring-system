const jwt = require('jsonwebtoken');
const db = require('../config/db');
const { getUserExtraMeta } = require('../services/fcmService');
const fallbackAuthStore = require('../services/fallbackAuthStore');
const crypto = require('crypto');

const configuredJwtSecret = process.env.JWT_SECRET;
if (process.env.NODE_ENV === 'production'
  && (!configuredJwtSecret || Buffer.byteLength(configuredJwtSecret, 'utf8') < 32)) {
  throw new Error('JWT_SECRET must be configured with at least 32 bytes in production.');
}
const JWT_SECRET = configuredJwtSecret || crypto.randomBytes(32).toString('hex');

function inferResponderRank(user, extra = {}) {
  const explicitRank = String(extra.responder_rank || user.responder_rank || '').toUpperCase();
  if (explicitRank === 'HEAD' || explicitRank === 'MEMBER') return explicitRank;

  const email = String(user.email || '').toLowerCase();
  if (email.includes('.member@')) return 'MEMBER';
  if (['pnp@arms.gov.ph', 'redcross@arms.gov.ph', 'fire@arms.gov.ph', 'medical@arms.gov.ph'].includes(email)) {
    return 'HEAD';
  }
  return 'MEMBER';
}

/**
 * Middleware: Verify JWT Bearer Token and load current user account status from PostgreSQL
 * (with a development-only runtime fallback when PostgreSQL is not configured).
 */
async function authenticateToken(req, res, next) {
  const authHeader = req.headers['authorization'];
  const token = authHeader && authHeader.startsWith('Bearer ') ? authHeader.split(' ')[1] : null;

  if (!token) {
    return res.status(401).json({ error: 'Authentication token missing or invalid' });
  }

  let decoded;
  try {
    decoded = jwt.verify(token, JWT_SECRET);
  } catch (err) {
    if (err.name === 'TokenExpiredError') {
      return res.status(401).json({ error: 'Authentication token has expired' });
    }
    return res.status(401).json({ error: 'Authentication token is invalid' });
  }

  try {
    const userResult = await db.query(
      'SELECT id, full_name, email, phone_number, address, avatar_url, role, responder_rank, account_status FROM profiles WHERE id = $1',
      [decoded.id]
    );

    if (userResult.rows.length > 0) {
      const user = userResult.rows[0];
      if (user.account_status !== 'ACTIVE') {
        return res.status(403).json({ error: 'Account is suspended or deactivated. Contact ARMS administrator.' });
      }
      const extra = getUserExtraMeta(user.id);
      const inferredRank = user.role === 'RESPONDER' ? inferResponderRank(user, extra) : null;
      req.user = {
        ...user,
        agency_type: decoded.agency_type || extra.agency_type || null,
        responder_rank: inferredRank,
        avatar_url: user.avatar_url || extra.avatar_url || null,
        address: user.address || extra.address || ''
      };
      return next();
    }
  } catch (error) {
    if (process.env.NODE_ENV === 'production') {
      console.error('[ARMS Auth] PostgreSQL profile lookup failed:', error.message);
      return res.status(503).json({ error: 'Authentication service is temporarily unavailable' });
    }
  }

  if (process.env.NODE_ENV === 'production') {
    return res.status(401).json({ error: 'User account no longer exists' });
  }

  const fbUser = fallbackAuthStore.findById(decoded.id);
  if (fbUser) {
    if (fbUser.account_status !== 'ACTIVE') {
      return res.status(403).json({ error: 'Account is suspended or deactivated. Contact ARMS administrator.' });
    }
    const extra = getUserExtraMeta(fbUser.id);
    const inferredRank = fbUser.role === 'RESPONDER' ? inferResponderRank(fbUser, extra) : null;
    req.user = {
      id: fbUser.id,
      full_name: fbUser.full_name,
      email: fbUser.email,
      phone_number: fbUser.phone_number,
      role: fbUser.role,
      responder_rank: inferredRank,
      account_status: fbUser.account_status,
      agency_type: fbUser.agency_type,
      agency: fbUser.agency,
      avatar_url: extra.avatar_url || null,
      address: fbUser.address || extra.address || ''
    };
    return next();
  }

  return res.status(401).json({ error: 'User account no longer exists' });
}

function requireRole(...allowedRoles) {
  return (req, res, next) => {
    if (!req.user || !allowedRoles.includes(req.user.role)) {
      return res.status(403).json({ error: 'Access denied. Required role not authorized.' });
    }
    next();
  };
}

module.exports = {
  authenticateToken,
  requireRole,
  JWT_SECRET,
  inferResponderRank
};
