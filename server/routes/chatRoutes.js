const express = require('express');
const ChatSession = require('../models/ChatSession');
const { requireAuth } = require('../middleware/auth');
const { chat } = require('../services/aiService');
const { cache, isDbReady, setCollectionCache } = require('../services/dataCache');

const router = express.Router();

function sessionOwnerKey(req) {
  if (req.user) return { field: 'userId', value: String(req.user._id || req.user.id) };
  const clientKey = req.headers['x-client-key'] || req.query.clientKey || req.body?.clientKey;
  if (clientKey && typeof clientKey === 'string') return { field: 'clientKey', value: clientKey.trim() };
  return null;
}

// GET /api/chat/sessions
router.get('/sessions', requireAuth, async (req, res) => {
  try {
    const owner = sessionOwnerKey(req);
    if (!owner) return res.json({ success: true, data: [] });

    let sessions = [];
    if (isDbReady()) {
      try {
        const filter = { [owner.field]: owner.value };
        sessions = await ChatSession.find(filter)
          .sort({ updatedAt: -1 })
          .limit(30)
          .select('title updatedAt createdAt messages');
      } catch {
        sessions = [];
      }
    }

    if (sessions.length === 0) {
      sessions = (cache.chat_sessions || [])
        .filter((s) => String(s[owner.field]) === owner.value)
        .sort((a, b) => new Date(b.updatedAt) - new Date(a.updatedAt))
        .slice(0, 30);
    }

    const data = sessions.map((s) => ({
      id: String(s._id),
      title: s.title,
      updatedAt: s.updatedAt,
      messageCount: (s.messages || []).length,
      preview: s.messages?.length ? s.messages[s.messages.length - 1].text.slice(0, 90) : '',
    }));

    res.json({ success: true, data });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// GET /api/chat/sessions/:id
router.get('/sessions/:id', requireAuth, async (req, res) => {
  try {
    const owner = sessionOwnerKey(req);
    if (!owner) return res.status(401).json({ success: false, message: 'Session owner required.' });

    let session = null;
    if (isDbReady()) {
      session = await ChatSession.findOne({ _id: req.params.id, [owner.field]: owner.value }).catch(() => null);
    }
    if (!session) {
      session = (cache.chat_sessions || []).find(
        (s) => String(s._id) === String(req.params.id) && String(s[owner.field]) === owner.value,
      );
    }
    if (!session) {
      return res.status(404).json({ success: false, message: 'Chat session not found.' });
    }
    res.json({
      success: true,
      session: {
        id: String(session._id),
        title: session.title,
        updatedAt: session.updatedAt,
        messages: session.messages || [],
      },
    });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// DELETE /api/chat/sessions/:id
router.delete('/sessions/:id', requireAuth, async (req, res) => {
  try {
    const owner = sessionOwnerKey(req);
    if (!owner) return res.status(401).json({ success: false, message: 'Session owner required.' });

    if (isDbReady()) {
      await ChatSession.deleteOne({ _id: req.params.id, [owner.field]: owner.value }).catch(() => {});
    }
    setCollectionCache(
      'chat_sessions',
      (cache.chat_sessions || []).filter(
        (s) => !(String(s._id) === String(req.params.id) && String(s[owner.field]) === owner.value),
      ),
    );
    res.json({ success: true });
  } catch (error) {
    res.status(500).json({ success: false, message: error.message });
  }
});

// POST /api/chat
router.post('/', requireAuth, async (req, res) => {
  try {
    const { question, sessionId, clientKey } = req.body || {};

    if (!question || typeof question !== 'string' || !question.trim()) {
      return res.status(400).json({ success: false, message: 'Please enter a question.' });
    }

    const q = question.trim();
    const owner = req.user
      ? { field: 'userId', value: String(req.user._id || req.user.id) }
      : (clientKey ? { field: 'clientKey', value: String(clientKey).trim() } : null);

    let dbSession = null;
    let localSession = null;

    if (sessionId && owner) {
      if (isDbReady()) {
        dbSession = await ChatSession.findOne({ _id: sessionId, [owner.field]: owner.value }).catch(() => null);
      }
      if (!dbSession) {
        localSession = (cache.chat_sessions || []).find(
          (s) => String(s._id) === String(sessionId) && String(s[owner.field]) === owner.value,
        );
      }
    }

    const active = dbSession || localSession;
    const history = active ? (active.messages || []).slice(-8) : [];
    const result = await chat(q, history);

    const newMessages = [
      { role: 'user', text: q, createdAt: new Date() },
      {
        role: 'assistant',
        text: result.answer,
        links: result.links || [],
        mapHighlights: result.mapHighlights || [],
        sources: result.sources || [],
        createdAt: new Date(),
      },
    ];

    let savedId = null;
    let savedTitle = q.slice(0, 60);

    if (owner) {
      if (isDbReady()) {
        try {
          if (!dbSession) {
            dbSession = new ChatSession({
              [owner.field]: owner.value,
              title: savedTitle,
              messages: [],
            });
          }
          dbSession.messages.push(...newMessages);
          await dbSession.save();
          savedId = String(dbSession._id);
          savedTitle = dbSession.title;
        } catch {
          // fall back to local cache session
        }
      }

      if (!savedId) {
        const list = [...(cache.chat_sessions || [])];
        if (!localSession) {
          localSession = {
            _id: `chat-${Date.now()}`,
            [owner.field]: owner.value,
            title: savedTitle,
            messages: [],
            createdAt: new Date().toISOString(),
            updatedAt: new Date().toISOString(),
          };
          list.unshift(localSession);
        }
        localSession.messages.push(...newMessages);
        localSession.updatedAt = new Date().toISOString();
        setCollectionCache('chat_sessions', list);
        savedId = String(localSession._id);
        savedTitle = localSession.title;
      }
    }

    res.json({
      success: true,
      sessionId: savedId,
      title: savedTitle,
      question: q,
      answer: result.answer,
      source: result.source,
      sources: result.sources || [],
      links: result.links || [],
      mapHighlights: result.mapHighlights || [],
    });
  } catch (error) {
    console.error('Chat API error:', error);
    res.status(500).json({ success: false, message: error.message });
  }
});

module.exports = router;
