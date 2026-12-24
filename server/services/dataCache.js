const fs = require('fs');
const path = require('path');
const bcrypt = require('bcryptjs');
const mongoose = require('mongoose');
const {
  buildCalendarRecords,
  buildClubsRecords,
  buildCoursesData,
  buildFacultyRecords,
  buildNotesLinks,
  buildScholarshipsRecords,
} = require('../data/dataBuilders');
const { buildNavigationFloors, NAVIGATION_LAYOUT_VERSION } = require('../data/navigationBuilder');

const LOCAL_STORE_PATH = path.join(__dirname, '..', 'data', '.local_store.json');

const cache = {
  calendar: null,
  clubs: null,
  courses: null,
  elective_options: null,
  specializations: null,
  scholarships: null,
  faculty: null,
  navigation: null,
  notes_links: null,
  web_knowledge: null,
  users: null,
  chat_sessions: null,
};

function isDbReady() {
  return mongoose.connection.readyState === 1 && Boolean(mongoose.connection.db);
}

function loadLocalFallbackStore() {
  try {
    if (fs.existsSync(LOCAL_STORE_PATH)) {
      return JSON.parse(fs.readFileSync(LOCAL_STORE_PATH, 'utf8'));
    }
  } catch {
    // ignore corrupt store
  }
  return {};
}

function persistLocalStore() {
  try {
    const snapshot = {
      calendar: cache.calendar,
      clubs: cache.clubs,
      courses: cache.courses,
      elective_options: cache.elective_options,
      specializations: cache.specializations,
      scholarships: cache.scholarships,
      faculty: cache.faculty,
      navigation: cache.navigation,
      notes_links: cache.notes_links,
      users: cache.users,
      chat_sessions: cache.chat_sessions,
    };
    fs.writeFileSync(LOCAL_STORE_PATH, JSON.stringify(snapshot), 'utf8');
  } catch {
    // ignore disk errors
  }
}

function initBaseDataSync() {
  const saved = loadLocalFallbackStore();
  const { courses, electiveOptions, specializations } = buildCoursesData();

  cache.calendar = saved.calendar || buildCalendarRecords().map((r, i) => ({ _id: `cal-${i + 1}`, ...r }));
  cache.clubs = saved.clubs || buildClubsRecords().map((r, i) => ({ _id: `club-${i + 1}`, ...r }));
  cache.courses = saved.courses || courses.map((r, i) => ({ _id: `crs-${i + 1}`, ...r }));
  cache.elective_options = saved.elective_options || electiveOptions.map((r, i) => ({ _id: `el-${i + 1}`, ...r }));
  cache.specializations = saved.specializations || specializations.map((r, i) => ({ _id: `sp-${i + 1}`, ...r }));
  cache.scholarships = saved.scholarships || buildScholarshipsRecords().map((r, i) => ({ _id: `sch-${i + 1}`, ...r }));
  cache.faculty = saved.faculty || buildFacultyRecords();
  const hasCurrentNav =
    Array.isArray(saved.navigation) &&
    saved.navigation.length === 8 &&
    saved.navigation.every((f) => f.layoutVersion === NAVIGATION_LAYOUT_VERSION);
  cache.navigation = hasCurrentNav
    ? saved.navigation
    : buildNavigationFloors().map((r, i) => ({ _id: `nav-${i + 1}`, ...r }));
  cache.notes_links = saved.notes_links || buildNotesLinks().map((r, i) => ({ _id: `note-${i + 1}`, ...r }));
  cache.web_knowledge = saved.web_knowledge || [];
  cache.chat_sessions = saved.chat_sessions || [];

  if (Array.isArray(saved.users) && saved.users.length > 0) {
    cache.users = saved.users;
  } else {
    cache.users = [
      {
        _id: 'user-admin-1',
        name: 'BMSathi Admin',
        email: 'admin@bmsce.ac.in',
        passwordHash: bcrypt.hashSync('Admin@123', 10),
        role: 'admin',
        department: 'Administration',
        semester: null,
        createdAt: new Date().toISOString(),
      },
      {
        _id: 'user-student-1',
        name: 'Demo Student',
        email: 'student@bmsce.ac.in',
        passwordHash: bcrypt.hashSync('Student@123', 10),
        role: 'student',
        department: 'Computer Science & Engineering',
        semester: 4,
        createdAt: new Date().toISOString(),
      },
    ];
  }
}

initBaseDataSync();

async function warmCacheFromDb() {
  if (!isDbReady()) return false;
  const db = mongoose.connection.db;
  const cols = [
    ['calendar', { startDate: 1, _id: 1 }],
    ['clubs', { name: 1 }],
    ['courses', { year: 1, semester: 1, sno: 1 }],
    ['elective_options', { slotKey: 1, optionNo: 1 }],
    ['specializations', {}],
    ['scholarships', { sno: 1, _id: 1 }],
    ['faculty', { name: 1, _id: 1 }],
    ['navigation', { floorNumber: 1 }],
    ['notes_links', { order: 1, _id: 1 }],
    ['web_knowledge', { updatedAt: -1 }],
  ];

  await Promise.all(
    cols.map(async ([name, sort]) => {
      try {
        const docs = await db.collection(name).find({}).sort(sort).toArray();
        if (name === 'navigation' && docs.some((d) => d.layoutVersion !== NAVIGATION_LAYOUT_VERSION)) {
          return;
        }
        if (docs.length > 0) cache[name] = docs;
      } catch {
        // keep memory cache if query fails
      }
    }),
  );
  persistLocalStore();
  return true;
}

async function getCollectionData(name, sort = {}) {
  if (Array.isArray(cache[name]) && cache[name].length > 0) {
    return cache[name];
  }
  if (isDbReady()) {
    try {
      const docs = await mongoose.connection.db.collection(name).find({}).sort(sort).toArray();
      cache[name] = docs;
      return docs;
    } catch {
      // fall through to memory cache
    }
  }
  return cache[name] || [];
}

function setCollectionCache(name, docs) {
  cache[name] = docs;
  persistLocalStore();
}

function invalidateAndRefresh(name, sort = {}) {
  if (!isDbReady()) return;
  mongoose.connection.db
    .collection(name)
    .find({})
    .sort(sort)
    .toArray()
    .then((docs) => {
      cache[name] = docs;
      persistLocalStore();
    })
    .catch(() => {});
}

module.exports = {
  cache,
  isDbReady,
  warmCacheFromDb,
  getCollectionData,
  setCollectionCache,
  invalidateAndRefresh,
  persistLocalStore,
};
