const jwt = require('jsonwebtoken');
const User = require('../models/User');
const { cache, isDbReady } = require('../services/dataCache');

function getJwtSecret() {
  return process.env.JWT_SECRET || 'bmsathi-dev-jwt-secret-change-in-prod';
}

function signToken(user) {
  const id = String(user._id || user.id);
  return jwt.sign(
    {
      sub: id,
      email: user.email,
      role: user.role,
      name: user.name,
    },
    getJwtSecret(),
    { expiresIn: '7d' },
  );
}

function extractBearer(req) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) return null;
  return header.slice(7).trim();
}

function toSafeUser(u) {
  if (!u) return null;
  if (typeof u.toSafeObject === 'function') return u.toSafeObject();
  return {
    id: String(u._id || u.id),
    name: u.name,
    email: u.email,
    role: u.role,
    department: u.department || '',
    semester: u.semester || null,
    createdAt: u.createdAt,
  };
}

async function resolveUserFromToken(token) {
  const payload = jwt.verify(token, getJwtSecret());
  if (isDbReady()) {
    try {
      const dbUser = await User.findById(payload.sub);
      if (dbUser) return dbUser;
    } catch {
      // fall through to local cache
    }
  }
  const localUser = (cache.users || []).find(
    (u) => String(u._id) === String(payload.sub) || u.email === payload.email,
  );
  if (localUser) return localUser;

  // Stateless token fallback if user exists in JWT
  return {
    _id: payload.sub,
    name: payload.name,
    email: payload.email,
    role: payload.role,
    department: '',
    semester: null,
  };
}

async function optionalAuth(req, res, next) {
  try {
    const token = extractBearer(req);
    if (!token) return next();
    const user = await resolveUserFromToken(token);
    if (user) req.user = user;
  } catch {
    // ignore invalid/expired token
  }
  next();
}

async function requireAuth(req, res, next) {
  try {
    const token = extractBearer(req);
    if (!token) {
      return res.status(401).json({ success: false, message: 'Authentication required. Please sign in.' });
    }
    const user = await resolveUserFromToken(token);
    if (!user) {
      return res.status(401).json({ success: false, message: 'Session expired or user no longer exists.' });
    }
    req.user = user;
    next();
  } catch {
    return res.status(401).json({ success: false, message: 'Invalid or expired authentication token.' });
  }
}

function requireAdmin(req, res, next) {
  if (!req.user) {
    return res.status(401).json({ success: false, message: 'Authentication required.' });
  }
  if (req.user.role !== 'admin') {
    return res.status(403).json({ success: false, message: 'Admin privileges are required for this action.' });
  }
  next();
}

module.exports = { signToken, optionalAuth, requireAuth, requireAdmin, toSafeUser };
