const jwt = require('jsonwebtoken');
const db = require('../config/db');
const { getUserExtraMeta } = require('../services/fcmService');
const fallbackAuthStore = require('../services/fallbackAuthStore');

const JWT_SECRET = process.env.JWT_SECRET || 'arms_default_jwt_secret_valencia_2026';

/**
 * Middleware: Verify JWT Bearer Token and load current user account status from PostgreSQL
 * (with automatic runtime fallback when PostgreSQL is not yet configured).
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
      'SELECT id, full_name, email, phone_number, role, account_status FROM profiles WHERE id = $1',
      [decoded.id]
    );

    if (userResult.rows.length > 0) {
      const user = userResult.rows[0];
      if (user.account_status !== 'ACTIVE') {
        return res.status(403).json({ error: 'Account is suspended or deactivated. Contact ARMS administrator.' });
      }
      const extra = getUserExtraMeta(user.id);
      const emailLower = String(user.email || '').toLowerCase();
      const inferredRank = user.role === 'RESPONDER'
        ? (extra.responder_rank || decoded.responder_rank || (emailLower.includes('.member@') ? 'MEMBER' : 'HEAD'))
        : null;
      req.user = {
        ...user,
        agency_type: decoded.agency_type || extra.agency_type || null,
        responder_rank: inferredRank,
        avatar_url: extra.avatar_url || null,
        address: extra.address || ''
      };
      return next();
    }
  } catch (_) {
    // PostgreSQL not running/configured yet — fall through to runtime store
  }

  const fbUser = fallbackAuthStore.findById(decoded.id);
  if (fbUser) {
    if (fbUser.account_status !== 'ACTIVE') {
      return res.status(403).json({ error: 'Account is suspended or deactivated. Contact ARMS administrator.' });
    }
    const extra = getUserExtraMeta(fbUser.id);
    const inferredRank = fbUser.role === 'RESPONDER'
      ? (fbUser.responder_rank || extra.responder_rank || decoded.responder_rank || 'HEAD')
      : null;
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
  JWT_SECRET
};
