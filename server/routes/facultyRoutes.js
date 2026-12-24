const express = require('express');
const router = express.Router();
const { requireAuth } = require('../middleware/auth');
const { getCollectionData } = require('../services/dataCache');

router.get('/search', requireAuth, async (req, res) => {
  try {
    const { name } = req.query;
    if (!name) {
      return res.status(400).json({ success: false, message: 'Please provide a faculty name' });
    }

    const q = String(name).trim().toLowerCase();
    const all = await getCollectionData('faculty', { name: 1, _id: 1 });
    const results = all
      .filter((f) =>
        `${f.name || ''} ${f.name_in_timetable || ''} ${f.name_in_directory || ''} ${f.short_code || ''}`
          .toLowerCase()
          .includes(q),
      )
      .slice(0, 20);

    res.json({ success: true, count: results.length, data: results });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

router.get('/:id/timetable', requireAuth, async (req, res) => {
  try {
    const id = Number(req.params.id);
    const all = await getCollectionData('faculty', { name: 1, _id: 1 });
    const faculty = all.find((f) => Number(f._id) === id || Number(f.id) === id);

    if (!faculty) {
      return res.status(404).json({ success: false, message: 'Faculty not found' });
    }

    res.json({ success: true, name: faculty.name, schedule: faculty.schedule || [] });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

module.exports = router;
