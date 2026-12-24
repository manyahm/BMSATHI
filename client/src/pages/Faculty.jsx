import { useMemo, useState } from 'react'
import Icon from '../components/Icons.jsx'
import Modal from '../components/Modal.jsx'
import PageHead from '../components/PageHead.jsx'
import Spot from '../components/Spot.jsx'
import useAsync from '../hooks/useAsync.js'
import { getFaculty } from '../services/data.js'

const stop = (e) => e.stopPropagation()

const DAYS = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT']

const PERIODS = [
  { p: 1, time: '08:00–08:55' },
  { p: 2, time: '08:55–09:50' },
  { p: 3, time: '09:50–10:45' },
  { p: 4, time: '10:20–11:15' },
  { p: 5, time: '11:15–12:10' },
  { p: 6, time: '12:10–13:05' },
  { p: 7, time: '13:05–14:00' },
  { p: 8, time: '14:00–14:55' },
  { p: 9, time: '14:55–15:50' },
  { p: 10, time: '15:50–16:45' },
  { p: 11, time: '16:45–17:40' },
]

const ordinal = (n) => {
  const s = ['th', 'st', 'nd', 'rd']
  const v = n % 100
  return n + (s[(v - 20) % 10] || s[v] || s[0])
}
const floorText = (fl) => {
  if (fl === undefined || fl === null || fl === '') return null
  if (typeof fl === 'number') return fl === 0 ? 'Ground floor' : `${ordinal(fl)} floor`
  return String(fl)
}

function completenessScore(f) {
  let score = 0
  if (f.email) score += 1
  if (f.mobile) score += 1
  if (f.cabin) score += 1
  if (f.floor !== undefined && f.floor !== null && f.floor !== '') score += 1
  if (f.designation) score += 1
  if (Array.isArray(f.schedule) && f.schedule.length > 0) score += 1
  return score
}

// Deterministic per-mount shuffle so order is random (not alphabetical) while React renders stay pure
function shuffleBucket(items, seed) {
  const arr = [...items]
  let s = seed
  for (let i = arr.length - 1; i > 0; i--) {
    s = (s * 1664525 + 1013904223) >>> 0
    const j = s % (i + 1)
    ;[arr[i], arr[j]] = [arr[j], arr[i]]
  }
  return arr
}

function orderFacultyByCompletenessAndRandom(faculty, seed) {
  const byScore = new Map()
  for (const f of faculty) {
    const score = completenessScore(f)
    if (!byScore.has(score)) byScore.set(score, [])
    byScore.get(score).push(f)
  }
  const scores = [...byScore.keys()].sort((a, b) => b - a)
  return scores.flatMap((sc) => shuffleBucket(byScore.get(sc), seed + sc * 97))
}

function Timetable({ person }) {
  const todayIdx = new Date().getDay() - 1
  const entries = Array.isArray(person.schedule) ? person.schedule : []

  if (entries.length === 0) {
    return <p className="count">No scheduled classes listed in timetable for this faculty member.</p>
  }

  return (
    <div className="tt-wrap tt-wrap--fit">
      <table className="tt tt--fit">
        <thead>
          <tr>
            <th />
            {PERIODS.map((slot) => (
              <th key={slot.p}>
                P{slot.p}
                <small>{slot.time}</small>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {DAYS.map((day, di) => {
            const dayEntries = entries.filter((e) => String(e.day).toUpperCase() === day)
            const cells = []
            for (let p = 1; p <= 11; p++) {
              const hit = dayEntries.find((e) => Number(e.start_period) === p)
              if (hit) {
                const span = Math.max(1, Number(hit.periods_covered) || (Number(hit.end_period) - Number(hit.start_period) + 1) || 1)
                cells.push(
                  <td key={p} colSpan={span} className={`tt__busy ${hit.is_lab ? 'tt__lab' : ''}`}>
                    <b>{hit.subject_section || 'Class'}</b>
                    <small>{hit.start_time}–{hit.end_time}{hit.is_lab ? ' · Lab' : ''}</small>
                  </td>,
                )
                p += span - 1
              } else {
                cells.push(<td key={p} className="tt__free">—</td>)
              }
            }
            return (
              <tr key={day} className={di === todayIdx ? 'is-today' : ''}>
                <th>{day}</th>
                {cells}
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

export default function Faculty() {
  const { data, error } = useAsync(getFaculty)
  const [q, setQ] = useState('')
  const [selected, setSelected] = useState(null)
  const [shuffleSeed] = useState(() => Math.floor(Math.random() * 1e9))

  const orderedFaculty = useMemo(
    () => orderFacultyByCompletenessAndRandom(data?.faculty ?? [], shuffleSeed),
    [data?.faculty, shuffleSeed],
  )

  const list = useMemo(() => {
    const term = q.trim().toLowerCase()
    if (!term) return orderedFaculty
    return orderedFaculty.filter((f) =>
      `${f.name || ''} ${f.short_code || ''} ${f.cabin || ''} ${f.designation || ''} ${f.email || ''}`
        .toLowerCase()
        .includes(term),
    )
  }, [orderedFaculty, q])

  const selFloor = selected && floorText(selected.floor)

  return (
    <div className="container page-section">
      <PageHead eyebrow="Directory" title="Faculty" sub="Find your teachers, cabins, contact info, and weekly timetables." />

      <div className="toolbar">
        <label className="search">
          <Icon name="search" size={18} />
          <input
            className="input input--pill"
            type="search"
            placeholder="Search by name, code, email, or cabin"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            aria-label="Search faculty"
          />
        </label>
        {data && (
          <p className="count" style={{ margin: 0 }}>
            {list.length} {list.length === 1 ? 'teacher' : 'teachers'}
          </p>
        )}
      </div>

      {error && <p className="form-error">Could not load faculty: {error}</p>}
      {!data && !error && <p className="count">Loading faculty directory…</p>}

      <div className="fac-grid">
        {list.map((f) => {
          const fl = floorText(f.floor)
          const location = [f.building, fl, f.cabin ? `Cabin ${f.cabin}` : ''].filter(Boolean).join(' · ')
          return (
            <Spot key={f._id || f.name} as="article" className="fcard" onClick={() => setSelected(f)}>
              <h2 className="fcard__name">
                {f.name}
                {f.short_code && <span className="fcard__code"> ({f.short_code})</span>}
              </h2>
              {f.designation && <p className="fcard__desig">{f.designation}</p>}
              <span className="tag tag--dept">{f.department}</span>
              <hr className="fcard__line" />

              <p className="fcard__row">
                <Icon name="door" size={16} />
                <span>{location || 'Location not listed'}</span>
              </p>

              {f.email ? (
                <a className="fcard__row fcard__link" href={`mailto:${f.email}`} onClick={stop}>
                  <Icon name="mail" size={16} /> <span>{f.email}</span>
                </a>
              ) : (
                <p className="fcard__row fcard__none"><Icon name="mail" size={16} /> <span>—</span></p>
              )}

              {f.mobile ? (
                <a className="fcard__row fcard__link" href={`tel:${String(f.mobile).replace(/[^\d+]/g, '')}`} onClick={stop}>
                  <Icon name="user" size={16} /> <span>{f.mobile}</span>
                </a>
              ) : (
                <p className="fcard__row fcard__none"><Icon name="user" size={16} /> <span>—</span></p>
              )}

              <div className="fcard__actions">
                <button type="button" className="fcard__sched" onClick={(e) => { stop(e); setSelected(f) }}>
                  <Icon name="calendar" size={16} /> Schedule <Icon name="arrow" size={14} />
                </button>
              </div>
            </Spot>
          )
        })}
      </div>

      {data && list.length === 0 && (
        <div className="empty">
          <Icon name="search" size={30} />
          <p>No teachers match “{q}”. Try a different name, email, or cabin.</p>
        </div>
      )}

      <Modal
        open={!!selected}
        onClose={() => setSelected(null)}
        wide
        title={selected?.name}
        subtitle={
          selected &&
          [selected.designation, selected.department, selected.building, selFloor, selected.cabin ? `Cabin ${selected.cabin}` : null]
            .filter(Boolean)
            .join(' · ')
        }
      >
        {selected && (
          <>
            <div className="mail-row">
              {selected.email && (
                <a className="mail" href={`mailto:${selected.email}`}>
                  <Icon name="mail" size={16} /> {selected.email}
                </a>
              )}
              {selected.mobile && (
                <a className="mail" href={`tel:${String(selected.mobile).replace(/[^\d+]/g, '')}`}>
                  <Icon name="user" size={16} /> {selected.mobile}
                </a>
              )}
            </div>
            {selected.directory_remarks && (
              <p className="count" style={{ marginBottom: 14 }}>{selected.directory_remarks}</p>
            )}
            <Timetable person={selected} />
          </>
        )}
      </Modal>
    </div>
  )
}
