const express = require('express');
const mongoose = require('mongoose');
const { requireAuth, requireAdmin } = require('../middleware/auth');
const { getCollectionData, isDbReady, setCollectionCache } = require('../services/dataCache');

const router = express.Router();
const navCollection = () => mongoose.connection.db.collection('navigation');

// GET /api/navigation - all floors sorted by floorNumber
router.get('/', requireAuth, async (req, res) => {
  try {
    const floors = await getCollectionData('navigation', { floorNumber: 1 });
    const sorted = [...floors].sort((a, b) => (a.floorNumber ?? 0) - (b.floorNumber ?? 0));
    res.json({
      success: true,
      count: sorted.length,
      data: sorted,
    });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// GET /api/navigation/search?q=... - search rooms & faculty cabins across all floors
router.get('/search', requireAuth, async (req, res) => {
  try {
    const q = String(req.query.q || '').trim().toLowerCase();
    if (!q) {
      return res.json({ success: true, count: 0, matches: [] });
    }

    const [floors, allFaculty] = await Promise.all([
      getCollectionData('navigation', { floorNumber: 1 }),
      getCollectionData('faculty', { name: 1 }),
    ]);

    const matches = [];
    for (const floor of floors) {
      for (const room of floor.rooms || []) {
        if (!room.interactive) continue;
        const hay = `${room.roomNo || ''} ${room.label || ''} ${room.type || ''} ${floor.floorName}`.toLowerCase();
        if (hay.includes(q)) {
          matches.push({
            floorKey: floor.floorKey,
            floorName: floor.floorName,
            floorNumber: floor.floorNumber,
            blockName: floor.blockName,
            roomId: room.id,
            roomNo: room.roomNo,
            label: room.label,
            type: room.type,
          });
        }
      }
    }

    const facResults = allFaculty
      .filter((f) => `${f.name || ''} ${f.cabin || ''} ${f.short_code || ''}`.toLowerCase().includes(q))
      .slice(0, 8);

    for (const fac of facResults) {
      const flNum = typeof fac.floor === 'number' ? fac.floor : Number(fac.floor);
      const floorDoc = floors.find((f) => f.floorNumber === flNum);
      if (!floorDoc) continue;
      const cabinStr = String(fac.cabin || '').trim();
      const matchedRoom =
        (floorDoc.rooms || []).find(
          (r) =>
            r.interactive &&
            !/toilet/i.test(r.label) &&
            cabinStr &&
            `${r.roomNo} ${r.label}`.toLowerCase().includes(cabinStr.toLowerCase()),
        ) ||
        (floorDoc.rooms || []).find((r) => r.interactive && r.type === 'cabin') ||
        (floorDoc.rooms || []).find(
          (r) => r.interactive && !/toilet/i.test(r.label) && /\b(staff|hod|research)\b/i.test(r.label),
        );

      if (matchedRoom) {
        matches.push({
          floorKey: floorDoc.floorKey,
          floorName: floorDoc.floorName,
          floorNumber: floorDoc.floorNumber,
          blockName: floorDoc.blockName,
          roomId: matchedRoom.id,
          roomNo: matchedRoom.roomNo,
          label: matchedRoom.label,
          type: matchedRoom.type,
          note: `${fac.name} · Cabin ${cabinStr || 'Staff'} (${fac.building || 'PJ Block'})`,
        });
      }
    }

    res.json({ success: true, count: matches.length, matches });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// GET /api/navigation/:floorKey - single floor
router.get('/:floorKey', requireAuth, async (req, res) => {
  try {
    const floors = await getCollectionData('navigation', { floorNumber: 1 });
    const floor = floors.find((f) => f.floorKey.toLowerCase() === req.params.floorKey.toLowerCase());
    if (!floor) {
      return res.status(404).json({ success: false, message: 'Floor not found' });
    }
    res.json({ success: true, data: floor });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// POST /api/navigation/:floorKey/rooms (Admin)
router.post('/:floorKey/rooms', requireAuth, requireAdmin, async (req, res) => {
  try {
    const { roomNo, label, type, x, y, width, height } = req.body || {};
    if (!label || !String(label).trim()) {
      return res.status(400).json({ success: false, message: 'Room label is required.' });
    }

    const floors = await getCollectionData('navigation', { floorNumber: 1 });
    const fIdx = floors.findIndex((f) => f.floorKey.toLowerCase() === req.params.floorKey.toLowerCase());
    if (fIdx === -1) {
      return res.status(404).json({ success: false, message: 'Floor not found.' });
    }
    const floor = floors[fIdx];

    const room = {
      id: `${floor.floorKey.toLowerCase()}-${Date.now()}`,
      roomNo: String(roomNo || '').trim(),
      label: String(label).trim(),
      type: ['class', 'lab', 'cabin', 'hall', 'office', 'util'].includes(type) ? type : 'class',
      x: Number(x) || 40,
      y: Number(y) || 40,
      width: Number(width) || 120,
      height: Number(height) || 70,
      interactive: true,
    };

    const updatedFloor = { ...floor, rooms: [...(floor.rooms || []), room] };
    if (isDbReady()) {
      await navCollection().updateOne({ floorKey: floor.floorKey }, { $push: { rooms: room } }).catch(() => {});
    }
    const next = [...floors];
    next[fIdx] = updatedFloor;
    setCollectionCache('navigation', next);

    res.status(201).json({ success: true, room, data: updatedFloor });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// PUT /api/navigation/:floorKey/rooms/:roomId (Admin)
router.put('/:floorKey/rooms/:roomId', requireAuth, requireAdmin, async (req, res) => {
  try {
    const { roomNo, label, type, x, y, width, height, interactive } = req.body || {};
    const floors = await getCollectionData('navigation', { floorNumber: 1 });
    const fIdx = floors.findIndex((f) => f.floorKey.toLowerCase() === req.params.floorKey.toLowerCase());
    if (fIdx === -1) {
      return res.status(404).json({ success: false, message: 'Floor not found.' });
    }
    const floor = floors[fIdx];

    const rooms = [...(floor.rooms || [])];
    const idx = rooms.findIndex((r) => r.id === req.params.roomId);
    if (idx === -1) {
      return res.status(404).json({ success: false, message: 'Room not found on this floor.' });
    }

    const curr = rooms[idx];
    rooms[idx] = {
      ...curr,
      roomNo: roomNo !== undefined ? String(roomNo).trim() : curr.roomNo,
      label: label !== undefined ? String(label).trim() : curr.label,
      type: type !== undefined && ['class', 'lab', 'cabin', 'hall', 'office', 'util', 'empty'].includes(type) ? type : curr.type,
      x: x !== undefined ? Number(x) : curr.x,
      y: y !== undefined ? Number(y) : curr.y,
      width: width !== undefined ? Number(width) : curr.width,
      height: height !== undefined ? Number(height) : curr.height,
      interactive: interactive !== undefined ? Boolean(interactive) : (label !== undefined ? Boolean(String(label).trim()) : curr.interactive),
    };

    const updatedFloor = { ...floor, rooms };
    if (isDbReady()) {
      await navCollection().updateOne({ floorKey: floor.floorKey }, { $set: { rooms } }).catch(() => {});
    }
    const next = [...floors];
    next[fIdx] = updatedFloor;
    setCollectionCache('navigation', next);

    res.json({ success: true, room: rooms[idx], data: updatedFloor });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// DELETE /api/navigation/:floorKey/rooms/:roomId (Admin)
router.delete('/:floorKey/rooms/:roomId', requireAuth, requireAdmin, async (req, res) => {
  try {
    const floors = await getCollectionData('navigation', { floorNumber: 1 });
    const fIdx = floors.findIndex((f) => f.floorKey.toLowerCase() === req.params.floorKey.toLowerCase());
    if (fIdx === -1) {
      return res.status(404).json({ success: false, message: 'Floor not found.' });
    }
    const floor = floors[fIdx];
    const rooms = (floor.rooms || []).filter((r) => r.id !== req.params.roomId);
    const updatedFloor = { ...floor, rooms };

    if (isDbReady()) {
      await navCollection().updateOne({ floorKey: floor.floorKey }, { $set: { rooms } }).catch(() => {});
    }
    const next = [...floors];
    next[fIdx] = updatedFloor;
    setCollectionCache('navigation', next);

    res.json({ success: true, data: updatedFloor });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

module.exports = router;
