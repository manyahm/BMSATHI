const express = require('express');
const bcrypt = require('bcryptjs');
const User = require('../models/User');
const { BMSCE_EMAIL_REGEX } = require('../models/User');
const { signToken, requireAuth, requireAdmin, toSafeUser } = require('../middleware/auth');
const { cache, isDbReady, setCollectionCache } = require('../services/dataCache');

const router = express.Router();
const ADMIN_INVITE_CODE = () => (process.env.ADMIN_INVITE_CODE || 'bmsce').trim().toLowerCase();

function deriveNameFromEmail(email) {
  const local = String(email || '').split('@')[0] || 'Student';
  return local
    .split(/[._-]+/)
    .filter(Boolean)
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');
}

// POST /api/auth/register
router.post('/register', async (req, res) => {
  try {
    const { name, email, password, role, adminCode, department, semester } = req.body || {};

    const cleanEmail = String(email || '').trim().toLowerCase();
    if (!BMSCE_EMAIL_REGEX.test(cleanEmail)) {
      return res.status(400).json({
        success: false,
        message: 'Access is restricted to official @bmsce.ac.in college emails.',
      });
    }
    if (!password || typeof password !== 'string' || password.length < 6) {
      return res.status(400).json({ success: false, message: 'Password must be at least 6 characters.' });
    }
    const cleanName = typeof name === 'string' && name.trim().length >= 2
      ? name.trim()
      : deriveNameFromEmail(cleanEmail);

    let existing = (cache.users || []).find((u) => u.email === cleanEmail);
    if (!existing && isDbReady()) {
      existing = await User.findOne({ email: cleanEmail }).catch(() => null);
    }
    if (existing) {
      return res.status(409).json({ success: false, message: 'An account with this email already exists.' });
    }

    let assignedRole = 'student';
    if (role === 'admin' || (adminCode && String(adminCode).trim())) {
      if (String(adminCode || '').trim().toLowerCase() !== ADMIN_INVITE_CODE()) {
        return res.status(403).json({
          success: false,
          message: 'Invalid Admin code. Leave it blank to register as a student.',
        });
      }
      assignedRole = 'admin';
    }

    const passwordHash = await bcrypt.hash(password, 10);
    let userObj = {
      _id: `user-${Date.now()}`,
      name: cleanName,
      email: cleanEmail,
      passwordHash,
      role: assignedRole,
      department: typeof department === 'string' ? department.trim() : '',
      semester: semester ? Number(semester) : null,
      createdAt: new Date().toISOString(),
    };

    if (isDbReady()) {
      try {
        const dbUser = await User.create({
          name: userObj.name,
          email: userObj.email,
          passwordHash,
          role: assignedRole,
          department: userObj.department,
          semester: userObj.semester,
        });
        userObj = dbUser;
      } catch (err) {
        if (err.code === 11000) {
          return res.status(409).json({ success: false, message: 'An account with this @bmsce.ac.in email already exists.' });
        }
      }
    }

    const safe = toSafeUser(userObj);
    setCollectionCache('users', [
      { ...userObj.toObject?.() || userObj, _id: safe.id },
      ...(cache.users || []).filter((u) => u.email !== cleanEmail),
    ]);

    const token = signToken(userObj);
    res.status(201).json({ success: true, token, user: safe });
  } catch (error) {
    console.error('Register error:', error);
    res.status(500).json({ success: false, message: error.message || 'Registration failed.' });
  }
});

// POST /api/auth/login
router.post('/login', async (req, res) => {
  try {
    const { email, password } = req.body || {};
    const cleanEmail = String(email || '').trim().toLowerCase();

    if (!BMSCE_EMAIL_REGEX.test(cleanEmail)) {
      return res.status(400).json({
        success: false,
        message: 'Only @bmsce.ac.in college emails can sign in.',
      });
    }
    if (!password || typeof password !== 'string') {
      return res.status(400).json({ success: false, message: 'Please enter your password.' });
    }

    let user = null;
    if (isDbReady()) {
      user = await User.findOne({ email: cleanEmail }).catch(() => null);
    }
    if (!user) {
      user = (cache.users || []).find((u) => u.email === cleanEmail) || null;
    }
    if (!user) {
      return res.status(401).json({ success: false, message: 'No account found for this email. Please register first.' });
    }

    const valid = await bcrypt.compare(password, user.passwordHash);
    if (!valid) {
      return res.status(401).json({ success: false, message: 'Incorrect password.' });
    }

    const token = signToken(user);
    res.json({ success: true, token, user: toSafeUser(user) });
  } catch (error) {
    console.error('Login error:', error);
    res.status(500).json({ success: false, message: error.message || 'Sign in failed.' });
  }
});

// GET /api/auth/me
router.get('/me', requireAuth, async (req, res) => {
  res.json({ success: true, user: toSafeUser(req.user) });
});

// PATCH /api/auth/me
router.patch('/me', requireAuth, async (req, res) => {
  try {
    const { name, department, semester } = req.body || {};
    if (typeof req.user.save === 'function') {
      if (name && typeof name === 'string' && name.trim().length >= 2) req.user.name = name.trim();
      if (typeof department === 'string') req.user.department = department.trim();
      if (semester === null || semester === '') req.user.semester = null;
      else if (semester !== undefined) {
        const s = Number(semester);
        if (s >= 1 && s <= 8) req.user.semester = s;
      }
      await req.user.save();
    } else {
      if (name && typeof name === 'string' && name.trim().length >= 2) req.user.name = name.trim();
      if (typeof department === 'string') req.user.department = department.trim();
      if (semester !== undefined) req.user.semester = semester ? Number(semester) : null;
    }
    res.json({ success: true, user: toSafeUser(req.user) });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// GET /api/auth/users (Admin only)
router.get('/users', requireAuth, requireAdmin, async (req, res) => {
  try {
    let users = cache.users || [];
    if (isDbReady()) {
      try {
        const dbUsers = await User.find({}).sort({ createdAt: -1 });
        if (dbUsers.length > 0) users = dbUsers;
      } catch {
        // fallback to cache
      }
    }
    res.json({ success: true, count: users.length, data: users.map(toSafeUser) });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// PATCH /api/auth/users/:id/role (Admin only)
router.patch('/users/:id/role', requireAuth, requireAdmin, async (req, res) => {
  try {
    const { role } = req.body || {};
    if (!['student', 'admin'].includes(role)) {
      return res.status(400).json({ success: false, message: 'Role must be student or admin.' });
    }
    let updatedUser = null;
    if (isDbReady()) {
      const target = await User.findById(req.params.id).catch(() => null);
      if (target) {
        target.role = role;
        await target.save();
        updatedUser = target;
      }
    }
    const list = cache.users || [];
    const idx = list.findIndex((u) => String(u._id) === String(req.params.id));
    if (idx !== -1) {
      list[idx] = { ...list[idx], role };
      setCollectionCache('users', list);
      if (!updatedUser) updatedUser = list[idx];
    }
    if (!updatedUser) {
      return res.status(404).json({ success: false, message: 'User not found.' });
    }
    res.json({ success: true, user: toSafeUser(updatedUser) });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

module.exports = router;
