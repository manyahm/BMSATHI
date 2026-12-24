const mongoose = require('mongoose');
const { searchWebKnowledge } = require('./webKnowledgeService');
const { getCollectionData } = require('./dataCache');

let geminiClient;
let groqClient;

async function getGemini() {
  if (!process.env.GEMINI_API_KEY) {
    throw new Error('GEMINI_API_KEY is missing');
  }
  if (!geminiClient) {
    const { GoogleGenAI } = await import('@google/genai');
    geminiClient = new GoogleGenAI({ apiKey: process.env.GEMINI_API_KEY });
  }
  return geminiClient;
}

async function getGroq() {
  if (!process.env.GROQ_API_KEY) {
    throw new Error('GROQ_API_KEY is missing');
  }
  if (!groqClient) {
    const Groq = (await import('groq-sdk')).default;
    groqClient = new Groq({ apiKey: process.env.GROQ_API_KEY });
  }
  return groqClient;
}

const COLLECTION_FIELDS = {
  calendar: ['title', 'type', 'appliesTo', 'month', 'startDate', 'endDate', 'originalDateText', 'note'],
  clubs: ['name', 'category', 'description', 'instagramLink'],
  courses: ['group', 'groupKey', 'semester', 'cycle', 'courseCode', 'courseName', 'category', 'type', 'note'],
  elective_options: ['electiveSlot', 'specialization', 'optionCode', 'optionName', 'groupKey'],
  scholarships: [
    'name',
    'category',
    'provider',
    'scholarshipType',
    'eligibleCategory',
    'eligibility',
    'amount',
    'lastDate',
    'status',
    'documents',
  ],
  faculty: ['name', 'name_in_timetable', 'name_in_directory', 'short_code', 'designation', 'department', 'building', 'cabin', 'email'],
  navigation: ['blockName', 'floorKey', 'floorName', 'department', 'rooms.label', 'rooms.roomNo', 'rooms.type'],
  notes_links: ['name', 'blurb', 'url'],
};

const STOP_WORDS = new Set([
  'where', 'what', 'when', 'which', 'who', 'how', 'is', 'are', 'was', 'were', 'the', 'a', 'an',
  'of', 'for', 'in', 'on', 'at', 'to', 'and', 'or', 'me', 'my', 'tell', 'find', 'show', 'give',
  'about', 'please', 'can', 'you', 'bmsce', 'bms', 'college', 'do', 'does', 'i', 'have',
]);

function extractFallbackKeywords(text) {
  return String(text || '')
    .toLowerCase()
    .replace(/[^a-z0-9\s-]/g, ' ')
    .split(/\s+/)
    .filter((w) => w.length > 1 && !STOP_WORDS.has(w))
    .slice(0, 8);
}

// Step 1: Gemini understands question + rewrites follow-ups using conversation history
async function understandQuestion(question, history = []) {
  const gemini = await getGemini();

  const recentHistory = history
    .slice(-6)
    .map((m) => `${m.role === 'user' ? 'Student' : 'Sathi'}: ${String(m.text || '').slice(0, 300)}`)
    .join('\n');

  const response = await gemini.models.generateContent({
    model: process.env.GEMINI_MODEL || 'gemini-2.5-flash',
    contents: `
You are the query-understanding & routing engine for BMSathi (BMS College of Engineering campus assistant).

Available MongoDB collections:
- calendar: academic calendar 2026-27, CIE/SEE exams, induction, holidays, vacations
- clubs: 52 BMSCE student clubs, categories, descriptions, Instagram links
- courses: Semester 1-8 & P/C-Cycle courses, codes, credits, categories
- elective_options: PEC / Skill Lab / elective choices per slot
- scholarships: 50 government & private scholarships, deadlines, amounts, eligibility, links
- faculty: 191 BMSCE teachers, cabins, floors, buildings, mobiles, weekly timetables
- navigation: PJ Block floor-wise maps (Ground to Seventh floor rooms, labs, seminar halls, auditoriums, cabins, lifts)
- notes_links: Notes & PYQs platforms (NoteGo, SkipXam, etc.)

Recent conversation:
${recentHistory || '(none)'}

Current student question:
"${question}"

Return ONLY valid JSON (no markdown fences):
{
  "standaloneQuery": "rewritten self-contained query resolving pronouns from history",
  "collections": ["faculty", "navigation"],
  "keywords": ["keyword1", "keyword2"],
  "useWeb": false,
  "needsMapHighlight": true
}

Rules:
- Select 1 to 4 relevant collections from the list above.
- Provide 2 to 8 concrete search keywords (include course codes, room numbers, floor names, professor names, month names, or abbreviations like CSE, AI, CIE, SEE, SSP, NSP).
- Set "useWeb": true if the question asks about official BMSCE college info not in the collections above (admissions, placements, hostel, history, rankings, syllabus portal, fee structure, contact info, general BMSCE policies, departments overview, etc.) OR as extra authoritative context from bmsce.ac.in.
- Set "needsMapHighlight": true if the user asks where a room, lab, hall, facility, floor, or faculty cabin is located.
- Do not answer the question.
`,
  });

  const raw = response.text || '';
  const cleaned = raw.replace(/```json|```/gi, '').trim();
  const parsed = JSON.parse(cleaned);

  const allowed = Object.keys(COLLECTION_FIELDS);
  return {
    standaloneQuery: typeof parsed.standaloneQuery === 'string' && parsed.standaloneQuery.trim()
      ? parsed.standaloneQuery.trim()
      : question,
    collections: Array.isArray(parsed.collections)
      ? parsed.collections.filter((c) => allowed.includes(c)).slice(0, 4)
      : [],
    keywords: Array.isArray(parsed.keywords)
      ? parsed.keywords.filter((k) => typeof k === 'string' && k.trim()).slice(0, 8)
      : [],
    useWeb: Boolean(parsed.useWeb),
    needsMapHighlight: Boolean(parsed.needsMapHighlight),
  };
}

function scoreDocument(doc, terms, fullQueryLower) {
  const flat = JSON.stringify(doc).toLowerCase();
  let score = 0;

  if (fullQueryLower.length > 3 && flat.includes(fullQueryLower)) {
    score += 12;
  }

  const titleFields = `${doc.name || ''} ${doc.title || ''} ${doc.courseName || ''} ${doc.courseCode || ''} ${doc.floorName || ''}`.toLowerCase();
  let matchedTerms = 0;

  for (const term of terms) {
    const t = term.toLowerCase();
    if (!t) continue;
    let termHit = false;
    if (titleFields.includes(t)) {
      score += 6;
      termHit = true;
    }
    if (flat.includes(t)) {
      score += 3;
      termHit = true;
    }
    if (termHit) matchedTerms += 1;
  }

  // Bonus for matching multiple distinct query terms
  score += matchedTerms * 2;
  return score;
}

// Step 2: Ranked retrieval across cached + MongoDB collections
async function retrieveData(collections, keywords, standaloneQuery) {
  const terms = [...new Set([
    ...keywords.map((k) => k.trim().slice(0, 80)),
    ...extractFallbackKeywords(standaloneQuery),
  ])].filter(Boolean).slice(0, 10);

  const fullQueryLower = standaloneQuery.toLowerCase().trim();
  const results = {};

  for (const name of collections) {
    if (!COLLECTION_FIELDS[name]) continue;
    const allDocs = await getCollectionData(name);

    if (name === 'notes_links') {
      results[name] = allDocs;
      continue;
    }

    if (name === 'navigation') {
      const scoredFloors = allDocs
        .map((floor) => {
          const matchingRooms = (floor.rooms || []).filter((r) => {
            if (!r.interactive) return false;
            const hay = `${r.roomNo || ''} ${r.label || ''} ${r.type || ''} ${floor.floorName} ${floor.floorKey}`.toLowerCase();
            return terms.some((t) => hay.includes(t.toLowerCase()));
          });
          const s = scoreDocument(
            { floorName: floor.floorName, floorKey: floor.floorKey, department: floor.department, rooms: matchingRooms },
            terms,
            fullQueryLower,
          );
          return {
            floor,
            matchingRooms,
            score: matchingRooms.length > 0 ? s + matchingRooms.length * 3 : s,
          };
        })
        .filter((x) => x.score > 0 || x.matchingRooms.length > 0)
        .sort((a, b) => b.score - a.score)
        .slice(0, 4)
        .map(({ floor, matchingRooms }) => ({
          blockName: floor.blockName,
          floorKey: floor.floorKey,
          floorNumber: floor.floorNumber,
          floorName: floor.floorName,
          department: floor.department,
          matchingRooms: matchingRooms.slice(0, 12).map((r) => ({
            id: r.id,
            roomNo: r.roomNo,
            label: r.label,
            type: r.type,
          })),
        }));
      results.navigation = scoredFloors;
      continue;
    }

    const semMatch = fullQueryLower.match(/\b(?:sem(?:ester)?)\s*(\d)\b/);
    const isPCycle = name === 'courses' && /\b(p[\s-]*cycle)\b/.test(fullQueryLower);
    const isCCycle = name === 'courses' && /\b(c[\s-]*cycle)\b/.test(fullQueryLower);
    const isSoonSch = name === 'scholarships' && /\b(closing\s*soon|soon|open|active|deadline)\b/.test(fullQueryLower);

    const scored = allDocs
      .map((doc) => {
        let s = scoreDocument(doc, terms, fullQueryLower);
        if (semMatch && Number(doc.semester) === Number(semMatch[1])) s += 15;
        if (isPCycle && doc.groupKey === 'p-cycle') s += 15;
        if (isCCycle && doc.groupKey === 'c-cycle') s += 15;
        if (isSoonSch && (doc.status === 'closing-soon' || doc.status === 'open')) s += 8;
        return { doc, score: s };
      })
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score)
      .slice(0, 12)
      .map(({ doc }) => {
        if (name === 'faculty') {
          return {
            _id: doc._id,
            name: doc.name,
            short_code: doc.short_code,
            designation: doc.designation,
            department: doc.department,
            building: doc.building,
            floor: doc.floor,
            cabin: doc.cabin,
            email: doc.email,
            mobile: doc.mobile,
            schedule: (doc.schedule || []).slice(0, 14),
          };
        }
        return doc;
      });

    results[name] = scored;
  }

  return results;
}

async function searchFaculty(question) {
  const ignoredWords = new Set([
    ...STOP_WORDS,
    'faculty', 'professor', 'prof', 'teacher', 'dr', 'doctor', 'sir', 'madam', 'maam',
    'cabin', 'office', 'room', 'location', 'contact', 'number', 'department', 'designation',
    'timetable', 'schedule', 'phone', 'mobile', 'floor', 'building', 'block', 'does', 'teach',
  ]);

  const terms = question
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, ' ')
    .split(/\s+/)
    .filter((word) => word.length > 1 && !ignoredWords.has(word));

  if (!terms.length) return [];

  const allFaculty = await getCollectionData('faculty');
  const getHay = (f) =>
    `${f.name || ''} ${f.name_in_timetable || ''} ${f.name_in_directory || ''} ${f.short_code || ''}`.toLowerCase();

  const exactAll = allFaculty.filter((f) => {
    const h = getHay(f);
    return terms.every((t) => h.includes(t));
  });
  if (exactAll.length > 0) return exactAll.slice(0, 8);

  return allFaculty
    .map((f) => {
      const h = getHay(f);
      const hits = terms.filter((t) => h.includes(t)).length;
      return { f, hits };
    })
    .filter((x) => x.hits > 0)
    .sort((a, b) => b.hits - a.hits)
    .slice(0, 6)
    .map((x) => x.f);
}

// Resolve map highlights from navigation rooms AND faculty cabins
async function resolveMapHighlights(standaloneQuery, retrievedNavigation = [], retrievedFaculty = []) {
  const floors = [...(await getCollectionData('navigation'))].sort(
    (a, b) => (a.floorNumber ?? 0) - (b.floorNumber ?? 0),
  );
  const highlights = [];
  const seen = new Set();

  const pushHighlight = (item) => {
    const key = `${item.floorKey}:${item.roomId}`;
    if (seen.has(key)) return;
    seen.add(key);
    highlights.push(item);
  };

  // 1. Faculty cabin -> floor highlight (prioritized when faculty matched)
  for (const fac of (retrievedFaculty || []).slice(0, 3)) {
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
      pushHighlight({
        floorKey: floorDoc.floorKey,
        floorName: floorDoc.floorName,
        roomId: matchedRoom.id,
        roomNo: matchedRoom.roomNo,
        label: matchedRoom.label,
        blockName: floorDoc.blockName,
        note: `${fac.name} · Cabin ${cabinStr || 'Staff'} (${fac.building || 'PJ Block'})`,
      });
    }
  }

  // 2. Direct room matches from navigation
  const genericRoomWords = new Set(['room', 'lab', 'hall', 'cabin', 'floor', 'block', 'area', 'section']);
  const qLow = standaloneQuery.toLowerCase();
  const qTerms = extractFallbackKeywords(standaloneQuery);
  const specificTerms = qTerms.filter((t) => !genericRoomWords.has(t));
  const roomNumMatch = qLow.match(/\b(\d{3})\b/);

  const scoredRooms = [];
  for (const floor of floors) {
    for (const room of floor.rooms || []) {
      if (!room.interactive) continue;
      const labelLow = (room.label || '').toLowerCase();
      const roomNoLow = (room.roomNo || '').toLowerCase();
      const hay = `${roomNoLow} ${labelLow} ${floor.floorName} ${floor.floorKey}`.toLowerCase();
      let score = 0;

      if (roomNumMatch && hay.includes(roomNumMatch[1])) score += 25;
      const cleanLabel = labelLow.replace(/\s*\([^)]*\)/g, '').trim();
      if (cleanLabel.length > 3 && qLow.includes(cleanLabel)) score += 22;

      for (const t of specificTerms) {
        if (labelLow.includes(t)) score += 8;
        if (roomNoLow.includes(t)) score += 8;
        if ((floor.floorKey || '').toLowerCase() === t) score += 5;
      }

      // Only add generic-word points if either a specific term also hit or no specific terms exist
      if (score > 0 || specificTerms.length === 0) {
        for (const t of qTerms) {
          if (genericRoomWords.has(t) && labelLow.includes(t)) score += 2;
        }
      }

      if (score >= 8) {
        scoredRooms.push({ floor, room, score });
      }
    }
  }

  scoredRooms
    .sort((a, b) => b.score - a.score)
    .slice(0, 6)
    .forEach(({ floor, room }) => {
      pushHighlight({
        floorKey: floor.floorKey,
        floorName: floor.floorName,
        roomId: room.id,
        roomNo: room.roomNo,
        label: room.label,
        blockName: floor.blockName,
        note: `${floor.floorName} · ${room.label}`,
      });
    });

  // Fallback to retrievedNavigation rooms if scoredRooms empty
  if (highlights.length === 0 && Array.isArray(retrievedNavigation)) {
    for (const navFloor of retrievedNavigation.slice(0, 2)) {
      for (const r of (navFloor.matchingRooms || []).slice(0, 4)) {
        pushHighlight({
          floorKey: navFloor.floorKey,
          floorName: navFloor.floorName,
          roomId: r.id,
          roomNo: r.roomNo,
          label: r.label,
          blockName: navFloor.blockName,
          note: `${navFloor.floorName} · ${r.label}`,
        });
      }
    }
  }

  return highlights.slice(0, 6);
}

function formatWebLinkLabel(w) {
  try {
    const u = new URL(w.url);
    const seg = u.pathname.split('/').filter(Boolean).pop() || '';
    if (seg) return `bmsce.ac.in: ${seg.replace(/-/g, ' ').slice(0, 26)}`;
  } catch {
    // ignore
  }
  return `Official: ${String(w.title || 'bmsce.ac.in').slice(0, 24)}`;
}

function buildActionLinks(collections, mapHighlights, webResults) {
  const links = [];
  const seen = new Set();
  const add = (label, to, external = false) => {
    if (seen.has(to)) return;
    seen.add(to);
    links.push({ label, to, external });
  };

  if (mapHighlights.length > 0) {
    const first = mapHighlights[0];
    add(
      `Highlight on Map (${first.floorName})`,
      `/map?floor=${encodeURIComponent(first.floorKey)}&room=${encodeURIComponent(first.roomId)}`,
    );
  }
  if (collections.includes('courses')) add('Courses', '/academics/courses');
  if (collections.includes('calendar')) add('Year Calendar', '/academics/calendar');
  if (collections.includes('notes_links')) add('Notes + PYQs', '/academics/notes');
  if (collections.includes('faculty')) add('Faculty Directory', '/faculty');
  if (collections.includes('scholarships')) add('Scholarships', '/scholarships');
  if (collections.includes('clubs')) add('Clubs', '/clubs');

  for (const w of (webResults || []).slice(0, 2)) {
    if (w.url) add(formatWebLinkLabel(w), w.url, true);
  }

  return links.slice(0, 4);
}

// Step 3: Groq generates final response with history + DB + official web context
function cleanAnswerText(text) {
  return String(text || '')
    .replace(/【[^】]*】/g, '')
    .replace(/^---+\s*$/gm, '')
    .replace(/^#{1,6}\s*/gm, '')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

async function generateWithGroq({ question, history, retrievedData, webResults }) {
  const groq = await getGroq();

  const historyMessages = history.slice(-6).map((m) => ({
    role: m.role === 'user' ? 'user' : 'assistant',
    content: String(m.text || ''),
  }));

  const contextPayload = {
    database: retrievedData,
    officialWebsite_bmsce_ac_in: webResults,
  };

  const completion = await groq.chat.completions.create({
    model: process.env.GROQ_MODEL || 'llama-3.3-70b-versatile',
    messages: [
      {
        role: 'system',
        content: `
You are BMSathi, the campus assistant for BMS College of Engineering (BMSCE), Bengaluru.

Formatting & Style Rules (CRITICAL):
- Give a **precise, condensed, natural-language answer in plain words** (2 to 5 concise sentences or up to 5 short bullet lines starting with "• ").
- Highlight ONLY the most important facts (room numbers, floor names, cabin numbers, dates, amounts, course codes, or deadlines) using **bold** (like **Sixth Floor**, **Cabin 412**, **31 Dec 2026**).
- NEVER output markdown tables (no "|" pipe tables), NEVER use horizontal rules ("---"), NEVER use headings ("###"), and NEVER print internal tags like "officialWebsite_bmsce_ac_in" or brackets like "【...】".
- Use ONLY the supplied database and bmsce.ac.in facts. Never invent details. If something is missing, say so briefly.
- When citing bmsce.ac.in, mention the clean link naturally at the end in one short line.
`,
      },
      ...historyMessages,
      {
        role: 'user',
        content: `Student question: ${question}\n\nVerified context:\n${JSON.stringify(contextPayload)}`,
      },
    ],
    temperature: 0.2,
  });

  return cleanAnswerText(completion.choices[0].message.content);
}

async function generateWithGemini({ question, history, retrievedData, webResults }) {
  const gemini = await getGemini();

  const recentHistory = history
    .slice(-6)
    .map((m) => `${m.role === 'user' ? 'Student' : 'Sathi'}: ${m.text}`)
    .join('\n');

  const response = await gemini.models.generateContent({
    model: process.env.GEMINI_MODEL || 'gemini-2.5-flash',
    contents: `
You are BMSathi, the campus assistant for BMS College of Engineering (BMSCE).
Answer in 2 to 5 condensed sentences or short bullet points ("• ") using ONLY the supplied context.
Use **bold** to highlight key facts (rooms, floors, cabins, dates, amounts, codes).
NEVER use markdown tables ("|"), headings ("###"), horizontal rules ("---"), or internal labels.

Conversation history:
${recentHistory || '(none)'}

Student question:
${question}

Context:
${JSON.stringify({ database: retrievedData, officialWebsite_bmsce_ac_in: webResults })}
`,
  });

  return cleanAnswerText(response.text);
}

async function chat(question, history = []) {
  let standaloneQuery = question;
  let collections = [];
  let keywords = [];
  let useWeb = false;
  let needsMapHighlight = false;
  let retrievalMode = 'gemini';

  try {
    const analysis = await understandQuestion(question, history);
    standaloneQuery = analysis.standaloneQuery;
    collections = analysis.collections;
    keywords = analysis.keywords;
    useWeb = analysis.useWeb;
    needsMapHighlight = analysis.needsMapHighlight;
  } catch (error) {
    console.error('Gemini understanding failed:', error.message);
    retrievalMode = 'keyword-fallback';
    collections = Object.keys(COLLECTION_FIELDS);
    keywords = extractFallbackKeywords(question);
    useWeb = true;
  }

  const facultyIntent =
    /\b(cabin|office|room|timetable|schedule|faculty|professor|prof|teacher|designation|department|contact|phone|mobile|hod|teach)\b/i.test(
      standaloneQuery,
    );

  const navIntent =
    needsMapHighlight ||
    /\b(where|map|floor|room|lab|seminar|auditorium|library|lift|toilet|washroom|board room|reception|cabin|block|locate|find)\b/i.test(
      standaloneQuery,
    );

  if (facultyIntent && !collections.includes('faculty')) collections.push('faculty');
  if (navIntent && !collections.includes('navigation')) collections.push('navigation');
  if (/\b(note|pyq|notego|skipxam|study material|paper)\b/i.test(standaloneQuery) && !collections.includes('notes_links')) {
    collections.push('notes_links');
  }
  if (/\b(elective|pec|skill lab|specialization)\b/i.test(standaloneQuery) && !collections.includes('elective_options')) {
    collections.push('elective_options');
  }

  const retrievedData = await retrieveData(collections, keywords, standaloneQuery);

  if (facultyIntent) {
    const facultyResults = await searchFaculty(standaloneQuery);
    if (facultyResults.length > 0) {
      retrievedData.faculty = facultyResults.map((doc) => ({
        _id: doc._id,
        name: doc.name,
        short_code: doc.short_code,
        designation: doc.designation,
        department: doc.department,
        building: doc.building,
        floor: doc.floor,
        cabin: doc.cabin,
        mobile: doc.mobile,
        schedule: (doc.schedule || []).slice(0, 14),
      }));
    }
  }

  const totalDbRecords = Object.values(retrievedData).reduce(
    (sum, docs) => sum + (Array.isArray(docs) ? docs.length : 0),
    0,
  );

  // Also query official bmsce.ac.in web knowledge when needed or when DB records are sparse
  let webResults = [];
  if (useWeb || totalDbRecords < 2 || /\b(bmsce|admission|placement|fee|hostel|principal|autonomous|vtu|naac|nba|nirf|contact|address|history|campus)\b/i.test(standaloneQuery)) {
    webResults = await searchWebKnowledge(standaloneQuery, keywords, true);
  }

  const mapHighlights = navIntent
    ? await resolveMapHighlights(standaloneQuery, retrievedData.navigation, retrievedData.faculty)
    : [];

  if (totalDbRecords === 0 && webResults.length === 0 && mapHighlights.length === 0) {
    return {
      answer:
        "I couldn't find matching details in the BMSathi database or on bmsce.ac.in. Could you rephrase with a specific course code, faculty name, room number, or topic?",
      source: 'none',
      sources: [],
      links: [{ label: 'Visit bmsce.ac.in', to: 'https://bmsce.ac.in/', external: true }],
      mapHighlights: [],
    };
  }

  const sources = [];
  if (totalDbRecords > 0) sources.push('BMSathi MongoDB');
  if (webResults.length > 0) sources.push('bmsce.ac.in');

  const links = buildActionLinks(collections, mapHighlights, webResults);

  try {
    const answer = await generateWithGroq({
      question,
      history,
      retrievedData,
      webResults,
    });
    return {
      answer,
      source: `${retrievalMode}+${webResults.length ? 'web+' : ''}mongodb+groq`,
      sources,
      links,
      mapHighlights,
    };
  } catch (error) {
    console.error('Groq failed, trying Gemini fallback:', error.message);
    const answer = await generateWithGemini({
      question,
      history,
      retrievedData,
      webResults,
    });
    return {
      answer,
      source: `${webResults.length ? 'web+' : ''}mongodb+gemini-fallback`,
      sources,
      links,
      mapHighlights,
    };
  }
}

module.exports = { chat, resolveMapHighlights };
