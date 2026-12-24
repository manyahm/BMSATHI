const mongoose = require('mongoose');
const cheerio = require('cheerio');
const { cache, isDbReady, setCollectionCache } = require('./dataCache');

const COLLECTION = 'web_knowledge';

const SEED_URLS = [
  'https://bmsce.ac.in/',
  'https://bmsce.ac.in/home/About-BMSCE',
  'https://bmsce.ac.in/home/Administration',
  'https://bmsce.ac.in/home/Admission-Process',
  'https://bmsce.ac.in/home/Under-Graduation',
  'https://bmsce.ac.in/home/Post-Graduation',
  'https://bmsce.ac.in/home/PhD',
  'https://bmsce.ac.in/home/Contact-us',
  'https://bmsce.ac.in/home/Life-at-BMSCE',
  'https://bmsce.ac.in/home/Syllabus',
  'https://bmsce.ac.in/home/FY-Deans-Desk',
  'https://bmsce.ac.in/home/International-Admissions',
  'https://bmsce.ac.in/home/Computer-Science-and-Engineering-About',
  'https://bmsce.ac.in/home/Information-Science-and-Engineering-About',
  'https://bmsce.ac.in/home/Electronics-and-Communication-Engineering-About',
  'https://bmsce.ac.in/home/Machine-Learning-AI-and-ML-About',
  'https://bmsce.ac.in/home/Artificial-Intelligence-and-Data-Science-About',
  'https://bmsce.ac.in/home/Computer-Science-and-Engineering-DS-About',
  'https://bmsce.ac.in/home/Mechanical-Engineering-About',
  'https://bmsce.ac.in/home/Civil-Engineering-About',
  'https://bmsce.ac.in/home/About-IIIC',
];

function cleanText(str) {
  return String(str || '').replace(/\s+/g, ' ').trim();
}

async function fetchAndParsePage(url) {
  const res = await fetch(url, {
    headers: {
      'User-Agent': 'BMSathi-Campus-Assistant/1.0',
      Accept: 'text/html,application/xhtml+xml',
    },
    signal: AbortSignal.timeout(9000),
  });
  if (!res.ok) {
    throw new Error(`HTTP ${res.status} for ${url}`);
  }
  const contentType = res.headers.get('content-type') || '';
  if (!contentType.includes('text/html')) {
    return null;
  }

  const html = await res.text();
  const $ = cheerio.load(html);

  const title = cleanText($('title').text()) || url;

  // Discover internal bmsce.ac.in links before stripping nav
  const discoveredLinks = [];
  $('a[href]').each((_, el) => {
    const href = $(el).attr('href');
    const text = cleanText($(el).text());
    if (!href || !text || text.length < 3 || text.length > 80) return;
    let full = href;
    if (href.startsWith('/')) full = `https://bmsce.ac.in${href}`;
    if (full.startsWith('https://bmsce.ac.in/') && !full.match(/\.(pdf|jpg|jpeg|png|gif|zip|doc|docx|xlsx)$/i)) {
      discoveredLinks.push({ text, url: full.split('#')[0] });
    }
  });

  // Remove non-content elements
  $('script, style, noscript, iframe, svg').remove();

  // Prefer main content containers if available on bmsce.ac.in
  const mainContainer = $('main, .main-content, #main, .content-area, .container').first();
  const root = mainContainer.length && cleanText(mainContainer.text()).length > 200 ? mainContainer : $('body');

  // Remove header/footer nav inside body to reduce noise
  root.find('header, footer, nav, .navbar, .footer').remove();

  const segments = [];
  root.find('h1, h2, h3, h4, p, li, td, th').each((_, el) => {
    const txt = cleanText($(el).text());
    if (txt.length >= 12) {
      segments.push(txt);
    }
  });

  const deduped = [...new Set(segments)];
  let content = deduped.join('\n');
  if (content.length < 150) {
    content = cleanText(root.text());
  }

  // Cap stored content length per page to keep MongoDB fast
  content = content.slice(0, 14000);

  return {
    url,
    title,
    content,
    discoveredLinks: [...new Map(discoveredLinks.map((l) => [l.url, l])).values()].slice(0, 60),
    sourceType: 'official-web',
    updatedAt: new Date(),
  };
}

async function syncOfficialWebsite(extraUrls = []) {
  const col = isDbReady() ? mongoose.connection.db.collection(COLLECTION) : null;

  const urls = [...new Set([...SEED_URLS, ...extraUrls])];
  let synced = 0;
  let failed = 0;
  const discoveredExtra = [];
  const collectedDocs = [...(cache.web_knowledge || [])];

  const upsertLocal = (doc) => {
    const idx = collectedDocs.findIndex((d) => d.url === doc.url);
    if (idx !== -1) collectedDocs[idx] = doc;
    else collectedDocs.unshift(doc);
  };

  for (const url of urls) {
    try {
      const parsed = await fetchAndParsePage(url);
      if (!parsed || !parsed.content) continue;

      if (url === 'https://bmsce.ac.in/') {
        for (const l of parsed.discoveredLinks) {
          if (/(placement|exam|hostel|library|scholar|fee|calendar|research|admission|about|sport|canteen)/i.test(`${l.text} ${l.url}`)) {
            discoveredExtra.push(l.url);
          }
        }
      }

      if (col) {
        await col.updateOne({ url: parsed.url }, { $set: parsed }, { upsert: true }).catch(() => {});
      }
      upsertLocal({ _id: `web-${synced + 1}`, ...parsed });
      synced++;
    } catch {
      failed++;
    }
  }

  const extraSet = [...new Set(discoveredExtra)].filter((u) => !urls.includes(u)).slice(0, 8);
  for (const url of extraSet) {
    try {
      const parsed = await fetchAndParsePage(url);
      if (!parsed || !parsed.content) continue;
      if (col) {
        await col.updateOne({ url: parsed.url }, { $set: parsed }, { upsert: true }).catch(() => {});
      }
      upsertLocal({ _id: `web-${synced + 1}`, ...parsed });
      synced++;
    } catch {
      failed++;
    }
  }

  setCollectionCache('web_knowledge', collectedDocs);
  return { synced, failed, totalUrls: urls.length + extraSet.length };
}

async function addCustomKnowledge({ title, content, url = 'https://bmsce.ac.in/', author = 'admin' }) {
  const doc = {
    title: cleanText(title),
    content: String(content || '').trim(),
    url: cleanText(url) || 'https://bmsce.ac.in/',
    sourceType: 'admin-note',
    author,
    updatedAt: new Date(),
  };
  let saved = { _id: `note-${Date.now()}`, ...doc };
  if (isDbReady()) {
    try {
      const res = await mongoose.connection.db.collection(COLLECTION).insertOne(doc);
      saved = { ...doc, _id: res.insertedId };
    } catch {
      // keep local cache doc
    }
  }
  setCollectionCache('web_knowledge', [saved, ...(cache.web_knowledge || [])]);
  return saved;
}

function tokenize(text) {
  const stop = new Set([
    'the', 'is', 'at', 'of', 'in', 'on', 'for', 'to', 'a', 'an', 'and', 'or', 'what', 'where',
    'when', 'how', 'who', 'which', 'tell', 'me', 'about', 'bmsce', 'bms', 'college', 'please',
  ]);
  return String(text || '')
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, ' ')
    .split(/\s+/)
    .filter((w) => w.length > 2 && !stop.has(w));
}

function extractRelevantSnippets(content, terms, maxLen = 1400) {
  const lines = String(content || '').split(/\n+/);
  const scored = lines.map((line, idx) => {
    const low = line.toLowerCase();
    let score = 0;
    for (const t of terms) {
      if (low.includes(t)) score += 3;
    }
    return { line, idx, score };
  });

  const hits = scored.filter((s) => s.score > 0).sort((a, b) => b.score - a.score);
  const selectedIdx = new Set();
  for (const h of hits.slice(0, 8)) {
    selectedIdx.add(h.idx);
    if (h.idx + 1 < lines.length) selectedIdx.add(h.idx + 1);
  }

  if (selectedIdx.size === 0) {
    return lines.slice(0, 8).join('\n').slice(0, maxLen);
  }

  const ordered = [...selectedIdx].sort((a, b) => a - b).map((i) => lines[i]);
  return ordered.join('\n').slice(0, maxLen);
}

async function searchWebKnowledge(query, keywords = [], allowLiveFetch = true) {
  const terms = [...new Set([...tokenize(query), ...keywords.map((k) => String(k).toLowerCase())])].slice(0, 10);

  let docs = [...(cache.web_knowledge || [])];
  if (docs.length === 0 && isDbReady()) {
    try {
      docs = await mongoose.connection.db.collection(COLLECTION).find({}).toArray();
      if (docs.length > 0) cache.web_knowledge = docs;
    } catch {
      docs = [];
    }
  }

  // If cache is empty, fetch homepage + key pages directly from bmsce.ac.in
  if (docs.length === 0 && allowLiveFetch) {
    try {
      const home = await fetchAndParsePage('https://bmsce.ac.in/');
      const admission = await fetchAndParsePage('https://bmsce.ac.in/home/Admission-Process');
      const about = await fetchAndParsePage('https://bmsce.ac.in/home/About-BMSCE');
      docs = [home, admission, about].filter(Boolean);
      cache.web_knowledge = docs;
    } catch {
      // ignore offline failure
    }
  }

  const scoreDocs = (list) =>
    list
      .map((doc) => {
        const hay = `${doc.title || ''} ${doc.url || ''} ${doc.content || ''}`.toLowerCase();
        let score = doc.sourceType === 'admin-note' ? 2 : 0;
        for (const t of terms) {
          if ((doc.title || '').toLowerCase().includes(t)) score += 6;
          if ((doc.url || '').toLowerCase().includes(t)) score += 4;
          if (hay.includes(t)) score += 3;
        }
        return { doc, score };
      })
      .filter((x) => x.score > 0)
      .sort((a, b) => b.score - a.score);

  let ranked = scoreDocs(docs);

  // On-demand live fetch of matching discovered links from bmsce.ac.in if score is weak
  if (allowLiveFetch && (ranked.length === 0 || ranked[0].score < 8) && terms.length > 0) {
    const candidateLinks = [];
    for (const d of docs) {
      for (const link of d.discoveredLinks || []) {
        const lHay = `${link.text} ${link.url}`.toLowerCase();
        let lScore = 0;
        for (const t of terms) {
          if (lHay.includes(t)) lScore += 1;
        }
        if (lScore > 0) candidateLinks.push({ url: link.url, score: lScore });
      }
    }
    const existingUrls = new Set(docs.map((d) => d.url));
    const toFetch = [...new Map(candidateLinks.map((c) => [c.url, c])).values()]
      .sort((a, b) => b.score - a.score)
      .filter((c) => !existingUrls.has(c.url))
      .slice(0, 3);

    if (toFetch.length > 0) {
      for (const item of toFetch) {
        try {
          const parsed = await fetchAndParsePage(item.url);
          if (parsed && parsed.content) {
            if (isDbReady()) {
              await mongoose.connection.db.collection(COLLECTION).updateOne({ url: parsed.url }, { $set: parsed }, { upsert: true }).catch(() => {});
            }
            docs.push(parsed);
          }
        } catch {
          // skip failed fetch
        }
      }
      setCollectionCache('web_knowledge', docs);
      ranked = scoreDocs(docs);
    }
  }

  return ranked.slice(0, 4).map(({ doc, score }) => ({
    title: doc.title,
    url: doc.url,
    sourceType: doc.sourceType,
    score,
    excerpt: extractRelevantSnippets(doc.content, terms, 1400),
  }));
}

module.exports = {
  syncOfficialWebsite,
  addCustomKnowledge,
  searchWebKnowledge,
};
