const express = require('express');
const mongoose = require('mongoose');
const { ObjectId } = require('mongodb');
const { requireAuth, requireAdmin } = require('../middleware/auth');
const { syncOfficialWebsite, addCustomKnowledge } = require('../services/webKnowledgeService');
const {
  cache,
  isDbReady,
  getCollectionData,
  setCollectionCache,
  invalidateAndRefresh,
} = require('../services/dataCache');

const router = express.Router();
const db = () => mongoose.connection.db;

function parseIdFilter(id) {
  if (ObjectId.isValid(id) && String(new ObjectId(id)) === id) {
    return { _id: new ObjectId(id) };
  }
  const num = Number(id);
  if (!Number.isNaN(num) && String(num) === String(id)) {
    return { _id: num };
  }
  return { _id: id };
}

function matchId(doc, rawId) {
  return String(doc._id) === String(rawId);
}

// ── READ ENDPOINTS (Fast cached + MongoDB backed) ───────────────

router.get('/calendar', requireAuth, async (req, res) => {
  try {
    const data = await getCollectionData('calendar', { startDate: 1, _id: 1 });
    res.json({ success: true, count: data.length, data });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/clubs', requireAuth, async (req, res) => {
  try {
    const data = await getCollectionData('clubs', { name: 1 });
    res.json({ success: true, count: data.length, data });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/courses', requireAuth, async (req, res) => {
  try {
    const [courses, electiveOptions, specializations] = await Promise.all([
      getCollectionData('courses', { year: 1, semester: 1, sno: 1 }),
      getCollectionData('elective_options', { slotKey: 1, optionNo: 1 }),
      getCollectionData('specializations', {}),
    ]);
    res.json({
      success: true,
      count: courses.length,
      data: courses,
      electiveOptions,
      specializations,
    });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/notes', requireAuth, async (req, res) => {
  try {
    const data = await getCollectionData('notes_links', { order: 1, _id: 1 });
    res.json({ success: true, count: data.length, data });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/notices', async (req, res) => {
  try {
    const docs = await getCollectionData('web_knowledge', { updatedAt: -1 });
    const notices = docs
      .filter((d) => d.sourceType === 'admin-note')
      .sort((a, b) => new Date(b.updatedAt || 0) - new Date(a.updatedAt || 0));
    res.json({ success: true, count: notices.length, data: notices });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/scholarships', requireAuth, async (req, res) => {
  try {
    const data = await getCollectionData('scholarships', { sno: 1, _id: 1 });
    res.json({ success: true, count: data.length, data });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/faculty', requireAuth, async (req, res) => {
  try {
    const data = await getCollectionData('faculty', { name: 1, _id: 1 });
    res.json({ success: true, count: data.length, data });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// ── ADMIN STATS & KNOWLEDGE ENDPOINTS ───────────────────────────

router.get('/admin/stats', requireAuth, requireAdmin, async (req, res) => {
  try {
    const [courses, calendar, faculty, scholarships, clubs, navigation, notes, webKnowledge] =
      await Promise.all([
        getCollectionData('courses'),
        getCollectionData('calendar'),
        getCollectionData('faculty'),
        getCollectionData('scholarships'),
        getCollectionData('clubs'),
        getCollectionData('navigation'),
        getCollectionData('notes_links'),
        getCollectionData('web_knowledge'),
      ]);

    let usersCount = (cache.users || []).length;
    if (isDbReady()) {
      try {
        usersCount = await db().collection('users').countDocuments();
      } catch {
        // fallback to cache count
      }
    }

    res.json({
      success: true,
      dbConnected: isDbReady(),
      stats: {
        courses: courses.length,
        calendar: calendar.length,
        faculty: faculty.length,
        scholarships: scholarships.length,
        clubs: clubs.length,
        navigation: navigation.length,
        notes: notes.length,
        webKnowledge: webKnowledge.length,
        users: usersCount,
      },
    });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/knowledge', requireAuth, requireAdmin, async (req, res) => {
  try {
    const docs = await getCollectionData('web_knowledge', { updatedAt: -1 });
    const pages = docs.map(({ content, ...rest }) => rest);
    const customNotes = docs.filter((d) => d.sourceType === 'admin-note');
    res.json({ success: true, pages, customNotes });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.post('/knowledge/sync', requireAuth, requireAdmin, async (req, res) => {
  try {
    const summary = await syncOfficialWebsite();
    invalidateAndRefresh('web_knowledge', { updatedAt: -1 });
    res.json({ success: true, ...summary });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.post('/knowledge/note', requireAuth, requireAdmin, async (req, res) => {
  try {
    const { title, content, url } = req.body || {};
    if (!title || !content) {
      return res.status(400).json({ success: false, message: 'Title and content are required.' });
    }
    const doc = await addCustomKnowledge({ title, content, url, author: req.user.email });
    res.status(201).json({ success: true, data: doc });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.delete('/knowledge/:id', requireAuth, requireAdmin, async (req, res) => {
  try {
    if (isDbReady()) {
      await db().collection('web_knowledge').deleteOne(parseIdFilter(req.params.id)).catch(() => {});
    }
    setCollectionCache(
      'web_knowledge',
      (cache.web_knowledge || []).filter((d) => !matchId(d, req.params.id)),
    );
    res.json({ success: true });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// ── GENERIC ADMIN CRUD FOR ALL DATA COLLECTIONS ─────────────────

const EDITABLE_COLLECTIONS = {
  calendar: 'calendar',
  clubs: 'clubs',
  courses: 'courses',
  notes: 'notes_links',
  scholarships: 'scholarships',
  faculty: 'faculty',
};

Object.entries(EDITABLE_COLLECTIONS).forEach(([routeKey, collectionName]) => {
  router.post(`/${routeKey}`, requireAuth, requireAdmin, async (req, res) => {
    try {
      const payload = { ...(req.body || {}) };
      delete payload._id;
      payload.updatedAt = new Date();
      payload.updatedBy = req.user.email;

      const current = await getCollectionData(collectionName);
      if (collectionName === 'faculty') {
        const maxId = current.reduce((m, x) => (typeof x._id === 'number' && x._id > m ? x._id : m), 200);
        payload._id = maxId + 1;
        payload.schedule = Array.isArray(payload.schedule) ? payload.schedule : [];
      }

      let inserted = { _id: payload._id || `${routeKey}-${Date.now()}`, ...payload };
      if (isDbReady()) {
        try {
          const result = await db().collection(collectionName).insertOne(payload);
          const fromDb = await db().collection(collectionName).findOne({ _id: result.insertedId });
          if (fromDb) inserted = fromDb;
        } catch {
          // keep local fallback insert
        }
      }

      setCollectionCache(collectionName, [inserted, ...current]);
      res.status(201).json({ success: true, data: inserted });
    } catch (error) {
      res.status(500).json({ success: false, message: error.message });
    }
  });

  router.put(`/${routeKey}/:id`, requireAuth, requireAdmin, async (req, res) => {
    try {
      const payload = { ...(req.body || {}) };
      delete payload._id;
      payload.updatedAt = new Date();
      payload.updatedBy = req.user.email;

      const current = await getCollectionData(collectionName);
      const idx = current.findIndex((d) => matchId(d, req.params.id));
      if (idx === -1) {
        return res.status(404).json({ success: false, message: 'Record not found.' });
      }

      let updated = { ...current[idx], ...payload };
      if (isDbReady()) {
        try {
          const filter = parseIdFilter(req.params.id);
          await db().collection(collectionName).updateOne(filter, { $set: payload });
          const fromDb = await db().collection(collectionName).findOne(filter);
          if (fromDb) updated = fromDb;
        } catch {
          // keep local update
        }
      }

      const next = [...current];
      next[idx] = updated;
      setCollectionCache(collectionName, next);
      res.json({ success: true, data: updated });
    } catch (error) {
      res.status(500).json({ success: false, message: error.message });
    }
  });

  router.delete(`/${routeKey}/:id`, requireAuth, requireAdmin, async (req, res) => {
    try {
      const current = await getCollectionData(collectionName);
      const exists = current.some((d) => matchId(d, req.params.id));
      if (!exists) {
        return res.status(404).json({ success: false, message: 'Record not found.' });
      }

      if (isDbReady()) {
        await db().collection(collectionName).deleteOne(parseIdFilter(req.params.id)).catch(() => {});
      }

      setCollectionCache(
        collectionName,
        current.filter((d) => !matchId(d, req.params.id)),
      );
      res.json({ success: true });
    } catch (error) {
      res.status(500).json({ success: false, message: error.message });
    }
  });
});

module.exports = router;
