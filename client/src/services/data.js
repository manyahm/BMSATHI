import { apiFetch } from './api.js'

const memCache = new Map()
const inflight = new Map()

function cached(key, fetcher) {
  const loader = () => {
    if (memCache.has(key)) return Promise.resolve(memCache.get(key))
    if (inflight.has(key)) return inflight.get(key)
    const p = fetcher()
      .then((val) => {
        memCache.set(key, val)
        inflight.delete(key)
        return val
      })
      .catch((err) => {
        inflight.delete(key)
        throw err
      })
    inflight.set(key, p)
    return p
  }
  loader.peek = () => memCache.get(key) ?? null
  return loader
}

export function clearDataCache() {
  memCache.clear()
  inflight.clear()
}

export const getDepartments = cached('departments', async () => {
  const res = await apiFetch('/api/departments')
  return res.data || []
})

export const getCourses = cached('courses', async () => {
  const res = await apiFetch('/api/courses')
  const raw = res.data || []
  const electiveOptions = res.electiveOptions || []
  const specializations = res.specializations || []

  const optionsBySlot = {}
  for (const opt of electiveOptions) {
    ;(optionsBySlot[opt.slotKey] ||= []).push(opt)
  }

  const mapRow = (c) => ({
    _id: c._id ?? c.id,
    id: c.id ?? c._id,
    code: c.courseCode || c.slotKey || 'ELECTIVE',
    name: c.courseName,
    credits: Number(c.credits) || 0,
    category: c.category || '',
    type: c.type || 'core',
    note: c.note || '',
    slotKey: c.slotKey || '',
    nonCredit: Boolean(c.nonCredit),
    lateralEntryOnly: Boolean(c.lateralEntryOnly),
    options: optionsBySlot[c.slotKey] || [],
  })

  const pCycle = raw.filter((c) => c.groupKey === 'p-cycle').map(mapRow)
  const cCycle = raw.filter((c) => c.groupKey === 'c-cycle').map(mapRow)

  const semesters = [3, 4, 5, 6, 7, 8].map((sem) => ({
    sem,
    rows: raw.filter((c) => Number(c.semester) === sem).map(mapRow),
  }))

  return { pCycle, cCycle, semesters, specializations, raw }
})

export const getNotes = cached('notes', async () => {
  const res = await apiFetch('/api/notes')
  return res.data || []
})

export const getNotices = cached('notices', async () => {
  const res = await apiFetch('/api/notices')
  return res.data || []
})

export const getCalendar = cached('calendar', async () => {
  const res = await apiFetch('/api/calendar')
  return res.data || []
})

export const getFaculty = cached('faculty', async () => {
  const res = await apiFetch('/api/faculty')
  const faculty = res.data || []
  const departments = [
    'All',
    ...Array.from(new Set(faculty.map((f) => f.department).filter(Boolean))).sort(),
  ]
  return { faculty, departments }
})

export const getScholarships = cached('scholarships', async () => {
  const res = await apiFetch('/api/scholarships')
  return res.data || []
})

export const getClubs = cached('clubs', async () => {
  const res = await apiFetch('/api/clubs')
  return res.data || []
})

export const getNavigationBundle = cached('navigation-bundle', async () => {
  const res = await apiFetch('/api/navigation')
  return {
    blocks: res.blocks || [],
    facilities: res.facilities || [],
    floors: res.data || [],
  }
})

export const getNavigation = cached('navigation', async () => {
  const bundle = await getNavigationBundle()
  return bundle.floors
})

export async function searchNavigation(query) {
  const res = await apiFetch(`/api/navigation/search?q=${encodeURIComponent(query)}`)
  return res.matches || []
}

export async function getMyClubMemberships() {
  const res = await apiFetch('/api/clubs/my-memberships')
  return res.data || []
}

export async function joinClub(clubId, message = '') {
  return apiFetch(`/api/clubs/${encodeURIComponent(clubId)}/join`, {
    method: 'POST',
    body: JSON.stringify({ message }),
  })
}

export async function leaveClub(clubId) {
  return apiFetch(`/api/clubs/${encodeURIComponent(clubId)}/join`, {
    method: 'DELETE',
  })
}

export async function getMyEventRegistrations() {
  const res = await apiFetch('/api/events/my-registrations')
  return res.data || []
}

export async function registerEvent(eventId) {
  return apiFetch(`/api/events/${encodeURIComponent(eventId)}/register`, {
    method: 'POST',
  })
}

export async function unregisterEvent(eventId) {
  return apiFetch(`/api/events/${encodeURIComponent(eventId)}/register`, {
    method: 'DELETE',
  })
}
