import { apiFetch, getClientKey } from './api.js'

export async function getChatStatus() {
  return apiFetch('/api/chat/status')
}

export async function askSathi(question, sessionId = null) {
  const res = await apiFetch('/api/chat', {
    method: 'POST',
    body: JSON.stringify({
      question,
      sessionId,
      clientKey: getClientKey(),
    }),
  })
  return {
    sessionId: res.sessionId,
    title: res.title,
    text: res.answer,
    source: res.source,
    sources: res.sources || [],
    links: res.links || [],
    mapHighlights: res.mapHighlights || [],
    demoMode: Boolean(res.demoMode),
  }
}

export async function getChatSessions() {
  const res = await apiFetch('/api/chat/sessions')
  return res.data || []
}

export async function getChatSession(id) {
  const res = await apiFetch(`/api/chat/sessions/${encodeURIComponent(id)}`)
  return res.session
}

export async function deleteChatSession(id) {
  return apiFetch(`/api/chat/sessions/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

export const SUGGESTIONS = [
  'Where is the AI Lab in PJ Block?',
  'Where is Dr. Jyothi S Nayak’s cabin and when is she free?',
  'What are the core courses in Semester 5?',
  'Which scholarships are closing soon?',
  'When are CIE 1 and SEE exams scheduled?',
  'Which clubs are available at BMSCE?',
]
