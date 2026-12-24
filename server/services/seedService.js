const bcrypt = require('bcryptjs');
const mongoose = require('mongoose');
const { buildNavigationFloors, NAVIGATION_LAYOUT_VERSION } = require('../data/navigationBuilder');
const { syncOfficialWebsite } = require('./webKnowledgeService');
const {
  buildCalendarRecords,
  buildClubsRecords,
  buildCoursesData,
  buildScholarshipsRecords,
  buildFacultyRecords,
  buildNotesLinks,
} = require('../data/dataBuilders');

async function ensureDefaultUsers(db) {
  const usersCol = db.collection('users');
  const adminHash = await bcrypt.hash('Admin@123', 10);
  const studentHash = await bcrypt.hash('Student@123', 10);

  await usersCol.updateOne(
    { email: 'admin@bmsce.ac.in' },
    {
      $setOnInsert: {
        name: 'BMSathi Admin',
        email: 'admin@bmsce.ac.in',
        passwordHash: adminHash,
        role: 'admin',
        department: 'Administration',
        semester: null,
        createdAt: new Date(),
        updatedAt: new Date(),
      },
    },
    { upsert: true },
  );

  await usersCol.updateOne(
    { email: 'student@bmsce.ac.in' },
    {
      $setOnInsert: {
        name: 'Demo Student',
        email: 'student@bmsce.ac.in',
        passwordHash: studentHash,
        role: 'student',
        department: 'Computer Science & Engineering',
        semester: 4,
        createdAt: new Date(),
        updatedAt: new Date(),
      },
    },
    { upsert: true },
  );
}

async function seedAll({ force = false, syncWeb = true } = {}) {
  const db = mongoose.connection.db;
  if (!db) throw new Error('MongoDB is not connected');

  const seedCollection = async (name, docs) => {
    const col = db.collection(name);
    if (!force) {
      const count = await col.countDocuments();
      if (count > 0) return { name, count, skipped: true };
    }
    await col.deleteMany({});
    if (docs.length > 0) {
      await col.insertMany(docs);
    }
    return { name, count: docs.length, skipped: false };
  };

  const results = [];
  results.push(await seedCollection('calendar', buildCalendarRecords()));
  results.push(await seedCollection('clubs', buildClubsRecords()));

  const { courses, electiveOptions, specializations } = buildCoursesData();
  results.push(await seedCollection('courses', courses));
  results.push(await seedCollection('elective_options', electiveOptions));
  results.push(await seedCollection('specializations', specializations));

  results.push(await seedCollection('scholarships', buildScholarshipsRecords()));
  results.push(await seedCollection('faculty', buildFacultyRecords()));

  const expectedNav = buildNavigationFloors();
  const navCol = db.collection('navigation');
  const existingNav = force
    ? []
    : await navCol.find({}, { projection: { layoutVersion: 1 } }).toArray();
  const navNeedsUpdate =
    force ||
    existingNav.length !== expectedNav.length ||
    existingNav.some((d) => d.layoutVersion !== NAVIGATION_LAYOUT_VERSION);
  if (navNeedsUpdate) {
    await navCol.deleteMany({});
    await navCol.insertMany(expectedNav);
    results.push({ name: 'navigation', count: expectedNav.length, skipped: false });
  } else {
    results.push({ name: 'navigation', count: existingNav.length, skipped: true });
  }

  results.push(await seedCollection('notes_links', buildNotesLinks()));

  await ensureDefaultUsers(db);

  if (syncWeb) {
    const webCount = await db.collection('web_knowledge').countDocuments();
    if (force || webCount === 0) {
      try {
        const webRes = await syncOfficialWebsite();
        results.push({ name: 'web_knowledge', count: webRes.synced, skipped: false });
      } catch (err) {
        console.warn('Web knowledge sync skipped:', err.message);
      }
    }
  }

  return results;
}

module.exports = {
  seedAll,
  buildCalendarRecords,
  buildClubsRecords,
  buildCoursesData,
  buildScholarshipsRecords,
  buildFacultyRecords,
  buildNotesLinks,
};
