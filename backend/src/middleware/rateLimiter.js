function createSlidingLimiter(windowMs, maxRequests, errorMessage) {
  try {
    const rateLimit = require('express-rate-limit');
    return rateLimit({
      windowMs,
      max: maxRequests,
      standardHeaders: true,
      legacyHeaders: false,
      message: { error: errorMessage }
    });
  } catch (e) {
    const hits = new Map();
    return (req, res, next) => {
      const key = req.ip || req.connection?.remoteAddress || 'global';
      const now = Date.now();
      const entry = hits.get(key) || { count: 0, resetAt: now + windowMs };
      if (now > entry.resetAt) {
        entry.count = 0;
        entry.resetAt = now + windowMs;
      }
      entry.count += 1;
      hits.set(key, entry);
      if (entry.count > maxRequests) {
        return res.status(429).json({ error: errorMessage });
      }
      next();
    };
  }
}

const authLimiter = createSlidingLimiter(
  15 * 60 * 1000,
  60,
  'Too many authentication attempts. Please try again in 15 minutes.'
);

const apiLimiter = createSlidingLimiter(
  15 * 60 * 1000,
  500,
  'Too many API requests. Please slow down and try again shortly.'
);

module.exports = {
  authLimiter,
  apiLimiter
};
