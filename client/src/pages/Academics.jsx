import { useMemo, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import Icon from '../components/Icons.jsx'
import PageHead from '../components/PageHead.jsx'
import Reveal from '../components/Reveal.jsx'
import Spot from '../components/Spot.jsx'
import useCountUp from '../hooks/useCountUp.js'
import useAsync from '../hooks/useAsync.js'
import { getCalendar, getCourses, getNotes } from '../services/data.js'
import { GRADES, GP } from '../data/grades.js'

const TABS = [
  { id: 'courses', label: 'Courses', icon: 'book' },
  { id: 'notes', label: 'Notes + PYQs', icon: 'notes' },
  { id: 'calendar', label: 'Year Calendar', icon: 'calendar' },
  { id: 'sgpa', label: 'SGPA Calculator', icon: 'calc' },
  { id: 'cgpa', label: 'CGPA Calculator', icon: 'calc' },
]

export default function Academics() {
  const { section } = useParams()
  const tab = TABS.find((t) => t.id === section)
  return tab ? <Detail tab={tab} /> : <Hub />
}

function Hub() {
  const navigate = useNavigate()
  const [subjects, setSubjects] = useState(6)
  const [semesters, setSemesters] = useState(2)
  const clamp = (v, max) => Math.max(1, Math.min(max, Number(v) || 1))

  return (
    <div className="container page-section">
      <PageHead eyebrow="Study" title="Academics" sub="Everything you need to plan, prepare and keep track of your semester." />

      <div className="acad-grid">
        <div className="acad-col">
          {[
            { id: 'courses', icon: 'book', title: 'Courses', sub: 'Real BMSCE semester-wise scheme & electives' },
            { id: 'notes', icon: 'notes', title: 'Notes + PYQs', sub: 'Syllabus & study material portals' },
            { id: 'calendar', icon: 'calendar', title: 'Year Calendar', sub: '2026–27 Holidays, CIEs & SEEs' },
          ].map((t, i) => (
            <Reveal key={t.id} delay={i * 100}>
              <Spot as={Link} to={`/academics/${t.id}`} className="atile">
                <span className="atile__icon"><Icon name={t.icon} size={24} /></span>
                <span className="atile__body">
                  <h2>{t.title}</h2>
                  <p>{t.sub}</p>
                </span>
                <Icon name="arrow" size={20} className="atile__arrow" />
              </Spot>
            </Reveal>
          ))}
        </div>

        <div className="acad-col">
          <Reveal delay={150}>
            <Spot as="form" className="atile atile--calc" onSubmit={(e) => { e.preventDefault(); navigate(`/academics/sgpa?n=${clamp(subjects, 12)}`) }}>
              <span className="atile__icon"><Icon name="calc" size={24} /></span>
              <span className="atile__body">
                <h2>SGPA calculator</h2>
                <label className="inline-field">
                  <span>No. of subjects</span>
                  <input className="input" type="number" min="1" max="12" value={subjects} onChange={(e) => setSubjects(e.target.value)} />
                </label>
              </span>
              <button className="btn btn--solid btn--sm" type="submit">Start <Icon name="arrow" size={16} /></button>
            </Spot>
          </Reveal>
          <Reveal delay={250}>
            <Spot as="form" className="atile atile--calc" onSubmit={(e) => { e.preventDefault(); navigate(`/academics/cgpa?n=${clamp(semesters, 8)}`) }}>
              <span className="atile__icon"><Icon name="calc" size={24} /></span>
              <span className="atile__body">
                <h2>CGPA calculator</h2>
                <label className="inline-field">
                  <span>No. of semesters</span>
                  <input className="input" type="number" min="1" max="8" value={semesters} onChange={(e) => setSemesters(e.target.value)} />
                </label>
              </span>
              <button className="btn btn--solid btn--sm" type="submit">Start <Icon name="arrow" size={16} /></button>
            </Spot>
          </Reveal>
        </div>
      </div>
    </div>
  )
}

function Detail({ tab }) {
  const [params] = useSearchParams()
  const n = Number(params.get('n')) || undefined

  return (
    <div className="container page-section">
      <div className="crumbs">
        <Link to="/academics" className="crumbs__back"><Icon name="arrowLeft" size={16} /> Academics</Link>
      </div>
      <PageHead eyebrow="Academics" title={tab.label} />

      <nav className="subnav" aria-label="Academics sections">
        {TABS.map((t) => (
          <Link key={t.id} to={`/academics/${t.id}`} className={`chip ${t.id === tab.id ? 'is-active' : ''}`}>
            {t.label}
          </Link>
        ))}
      </nav>

      {tab.id === 'courses' && <Courses />}
      {tab.id === 'notes' && <Notes />}
      {tab.id === 'calendar' && <YearCalendar />}
      {tab.id === 'sgpa' && <Sgpa key={`sgpa-${n}`} n={n || 6} />}
      {tab.id === 'cgpa' && <Cgpa key={`cgpa-${n}`} n={n || 2} />}
    </div>
  )
}

/* ───────────────────────── Courses ───────────────────────── */
function CycleTable({ title, rows }) {
  const total = rows.reduce((s, r) => s + (Number(r.credits) || 0), 0)
  return (
    <Spot className="panel">
      <h2 className="panel__title">{title}</h2>
      <div className="table-wrap">
        <table className="table">
          <thead>
            <tr>
              <th>S.No</th>
              <th>Course Code</th>
              <th>Course Name</th>
              <th>Cat.</th>
              <th className="num">Credits</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r, i) => (
              <tr key={r._id || r.slotKey || `${r.code}-${i}`}>
                <td>{i + 1}</td>
                <td className="mono">{r.code}</td>
                <td>
                  <div>{r.name}</div>
                  {r.note && <small className="course-note">{r.note}</small>}
                  {r.options?.length > 0 && (
                    <details className="elective-details">
                      <summary>View {r.options.length} elective options</summary>
                      <ul>
                        {r.options.map((opt) => (
                          <li key={`${opt.slotKey}-${opt.optionNo}`}>
                            <span className="mono">{opt.optionCode}</span>
                            {opt.optionName ? ` — ${opt.optionName}` : ''}
                            {opt.specialization ? ` (${opt.specialization})` : ''}
                          </li>
                        ))}
                      </ul>
                    </details>
                  )}
                </td>
                <td><span className="tag">{r.category || r.type || 'Core'}</span></td>
                <td className="num">{r.credits}</td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr><td colSpan="4">Total credits</td><td className="num">{total}</td></tr>
          </tfoot>
        </table>
      </div>
    </Spot>
  )
}

function Courses() {
  const { data, error } = useAsync(getCourses)
  const [sel, setSel] = useState('y1')

  if (error) return <p className="form-error">Could not load courses: {error}</p>
  if (!data) return <p className="count">Loading courses…</p>

  const current = typeof sel === 'number' ? data.semesters.find((s) => s.sem === sel) : null

  return (
    <>
      <div className="chips sem-chips" role="tablist" aria-label="Semester">
        <button role="tab" aria-selected={sel === 'y1'} className={`chip ${sel === 'y1' ? 'is-active' : ''}`} onClick={() => setSel('y1')}>
          Sem 1 &amp; 2 (P / C Cycle)
        </button>
        {data.semesters.map((s) => (
          <button key={s.sem} role="tab" aria-selected={sel === s.sem} className={`chip ${sel === s.sem ? 'is-active' : ''}`} onClick={() => setSel(s.sem)}>
            Sem {s.sem}
          </button>
        ))}
      </div>

      {current ? (
        <div className="sem-single" key={current.sem}>
          <Reveal>
            <CycleTable title={`Semester ${current.sem}`} rows={current.rows} />
          </Reveal>
        </div>
      ) : (
        <div className="two-col" key="y1">
          <Reveal><CycleTable title="P-Cycle" rows={data.pCycle} /></Reveal>
          <Reveal delay={120}><CycleTable title="C-Cycle" rows={data.cCycle} /></Reveal>
        </div>
      )}
    </>
  )
}

/* ───────────────────────── Notes + PYQs ───────────────────────── */
function Notes() {
  const { data, error } = useAsync(getNotes)
  if (error) return <p className="form-error">Could not load notes links: {error}</p>
  if (!data) return <p className="count">Loading…</p>

  return (
    <div className="two-col">
      {data.map((l, i) => {
        const live = Boolean(l.url) && l.url !== '#'
        const props = live ? { as: 'a', href: l.url, target: '_blank', rel: 'noreferrer' } : { as: 'div' }
        return (
          <Reveal key={l._id || l.name} delay={(i % 2) * 120}>
            <Spot {...props} className={`linkcard ${live ? '' : 'is-soon'}`}>
              <span className="atile__icon"><Icon name="link" size={24} /></span>
              <h2>{l.name}</h2>
              <p>{l.blurb}</p>
              {live ? (
                <span className="hcard__go">Open link <Icon name="external" size={16} /></span>
              ) : (
                <span className="hcard__go hcard__go--soon">Link not added yet (Admin can update)</span>
              )}
            </Spot>
          </Reveal>
        )
      })}
    </div>
  )
}

/* ───────────────────────── Year calendar ───────────────────────── */
const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December']
const pad = (x) => String(x).padStart(2, '0')
const parseIso = (s) => { const [y, m, d] = String(s).slice(0, 10).split('-').map(Number); return new Date(y, m - 1, d) }
const iso = (y, m, d) => `${y}-${pad(m + 1)}-${pad(d)}`
const calType = (ev) => (ev?.type === 'holiday' || /holiday/i.test(`${ev?.type || ''} ${ev?.rawType || ''}`) ? 'holiday' : (ev?.type || 'event'))

function expandDays(ev) {
  if (!ev.startDate) return []
  const out = []
  const start = parseIso(ev.startDate)
  const end = ev.endDate ? parseIso(ev.endDate) : start
  for (let d = new Date(start); d <= end; d.setDate(d.getDate() + 1)) {
    out.push(iso(d.getFullYear(), d.getMonth(), d.getDate()))
  }
  return out
}

function rangeLabel(ev) {
  if (!ev.startDate) return ev.originalDateText || 'TBA'
  const a = parseIso(ev.startDate)
  if (!ev.endDate || ev.endDate === ev.startDate) return `${a.getDate()} ${MONTHS[a.getMonth()].slice(0, 3)}`
  const b = parseIso(ev.endDate)
  return a.getMonth() === b.getMonth()
    ? `${a.getDate()}–${b.getDate()} ${MONTHS[a.getMonth()].slice(0, 3)}`
    : `${a.getDate()} ${MONTHS[a.getMonth()].slice(0, 3)} – ${b.getDate()} ${MONTHS[b.getMonth()].slice(0, 3)}`
}

const TYPE_LABEL = { holiday: 'Holiday', cie: 'CIE', see: 'SEE', event: 'Academic Event' }

function YearCalendar() {
  const { data: events, error } = useAsync(getCalendar)
  const now = new Date()
  const [year, setYear] = useState(2026)
  const [month, setMonth] = useState(8) // September 2026 (start of semester)
  const [semFilter, setSemFilter] = useState('All')

  const filteredEvents = useMemo(() => {
    const all = events || []
    if (semFilter === 'All') return all
    if (semFilter === 'Holidays') return all.filter((e) => calType(e) === 'holiday')
    return all.filter((e) => {
      if (calType(e) === 'holiday') return true
      const ap = String(e.appliesTo || '').toLowerCase()
      if (semFilter === 'I Sem') return /\bi\b/.test(ap) && !/^iii|^vii/.test(ap.trim())
      if (semFilter === 'III & V Sem') return ap.includes('iii') || /\bv\b/.test(ap)
      if (semFilter === 'VII Sem') return ap.includes('vii')
      return true
    })
  }, [events, semFilter])

  const datedEvents = useMemo(() => filteredEvents.filter((e) => e.startDate), [filteredEvents])
  const undatedEvents = useMemo(() => filteredEvents.filter((e) => !e.startDate), [filteredEvents])

  const dayMap = useMemo(() => {
    const map = {}
    datedEvents.forEach((ev) => expandDays(ev).forEach((day) => (map[day] ||= []).push(ev)))
    return map
  }, [datedEvents])

  if (error) return <p className="form-error">Could not load calendar: {error}</p>
  if (!events) return <p className="count">Loading academic calendar…</p>

  const countFor = (m) =>
    new Set(
      Object.entries(dayMap)
        .filter(([k]) => {
          const dt = parseIso(k)
          return dt.getFullYear() === year && dt.getMonth() === m
        })
        .flatMap(([, v]) => v),
    ).size

  const hasHolidayIn = (yr, m) =>
    datedEvents.some(
      (ev) =>
        calType(ev) === 'holiday' &&
        expandDays(ev).some((d) => {
          const dt = parseIso(d)
          return dt.getFullYear() === yr && (m == null || dt.getMonth() === m)
        }),
    )

  const holidayCountForYear = (yr) =>
    datedEvents.filter(
      (ev) => calType(ev) === 'holiday' && String(ev.startDate).startsWith(String(yr)),
    ).length

  const firstHolidayMonth2027 = (() => {
    const first = datedEvents
      .filter((ev) => calType(ev) === 'holiday' && String(ev.startDate).startsWith('2027'))
      .sort((a, b) => a.startDate.localeCompare(b.startDate))[0]
    return first ? parseIso(first.startDate).getMonth() : 0
  })()

  const monthEvents = datedEvents
    .filter((ev) =>
      expandDays(ev).some((d) => {
        const dt = parseIso(d)
        return dt.getFullYear() === year && dt.getMonth() === month
      }),
    )
    .sort((a, b) => a.startDate.localeCompare(b.startDate))

  const first = new Date(year, month, 1).getDay()
  const daysIn = new Date(year, month + 1, 0).getDate()
  const cells = [...Array(first).fill(null), ...Array.from({ length: daysIn }, (_, i) => i + 1)]
  const todayKey = iso(now.getFullYear(), now.getMonth(), now.getDate())

  return (
    <div className="cal">
      <Reveal className="cal__months">
        <div className="chips" style={{ marginBottom: 14 }}>
          {[2026, 2027].map((y) => {
            const hCount = holidayCountForYear(y)
            return (
              <button
                key={y}
                className={`chip ${year === y ? 'is-active' : ''}`}
                onClick={() => {
                  setYear(y)
                  setMonth(y === 2026 ? 8 : firstHolidayMonth2027)
                }}
              >
                {y}{hCount > 0 ? ` · ${hCount} Holidays` : ''}
              </button>
            )
          })}
        </div>
        <p className="cal__year">{year}</p>
        <ul>
          {MONTHS.map((m, i) => {
            const hasHol = hasHolidayIn(year, i)
            return (
              <li key={m}>
                <button className={`cal__month ${i === month ? 'is-active' : ''}`} onClick={() => setMonth(i)}>
                  <span>{m}</span>
                  <span className="cal__badges">
                    {hasHol && <i className="cal__holiday-pip" title="Includes public holiday" />}
                    {countFor(i) > 0 && <span className="cal__count">{countFor(i)}</span>}
                  </span>
                </button>
              </li>
            )
          })}
        </ul>
      </Reveal>

      <Reveal delay={120}>
        <Spot className="panel cal__view" key={`${year}-${month}-${semFilter}`}>
          <div className="chips" style={{ marginBottom: 14 }} role="group" aria-label="Filter calendar by semester">
            {['All', 'I Sem', 'III & V Sem', 'VII Sem', 'Holidays'].map((sf) => (
              <button
                key={sf}
                type="button"
                className={`chip ${semFilter === sf ? 'is-active' : ''}`}
                onClick={() => setSemFilter(sf)}
              >
                {sf}
              </button>
            ))}
          </div>
          <div className="cal__head">
            <h2 className="panel__title" style={{ margin: 0 }}>{MONTHS[month]} <span>{year}</span></h2>
            <div className="cal__legend" aria-label="Calendar legend">
              <span><i className="cal__dot cal__dot--holiday" /> Public Holiday</span>
              <span><i className="cal__dot cal__dot--cie" /> CIE</span>
              <span><i className="cal__dot cal__dot--see" /> SEE</span>
              <span><i className="cal__dot cal__dot--event" /> Academic Event</span>
            </div>
          </div>

          {holidayCountForYear(year) === 0 && holidayCountForYear(2027) > 0 && (
            <div className="cal__holiday-note">
              <span>No public holidays are scheduled in {year}. All {holidayCountForYear(2027)} BMSCE public holidays are in <strong>2027</strong> (plus all Sundays, 2nd &amp; 4th Saturdays).</span>
              <button
                type="button"
                className="cal__holiday-jump"
                onClick={() => {
                  setYear(2027)
                  setMonth(firstHolidayMonth2027)
                }}
              >
                View 2027 Holidays →
              </button>
            </div>
          )}

          <div className="cal__grid" role="grid">
            {['S', 'M', 'T', 'W', 'T', 'F', 'S'].map((d, i) => <span key={i} className="cal__dow">{d}</span>)}
            {cells.map((d, i) => {
              if (!d) return <span key={`b${i}`} />
              const key = iso(year, month, d)
              const evs = dayMap[key]
              const primary = evs?.find((e) => calType(e) === 'holiday') || evs?.[0]
              const primaryType = primary ? calType(primary) : ''
              return (
                <span key={key} title={evs?.map((e) => e.title).join(', ')} className={`cal__day ${primaryType ? `has-${primaryType}` : ''} ${key === todayKey ? 'is-today' : ''}`}>
                  {d}
                </span>
              )
            })}
          </div>

          <ul className="cal__events">
            {monthEvents.length === 0 && <li className="cal__empty">No holidays or academic events listed this month.</li>}
            {monthEvents.map((ev) => {
              const t = calType(ev)
              return (
                <li key={ev._id || ev.title + ev.startDate}>
                  <span className={`tag tag--${t}`}>{TYPE_LABEL[t] || ev.rawType}</span>
                  <strong>{rangeLabel(ev)}</strong>
                  <span>{ev.title}</span>
                  {ev.appliesTo && <small className="cal__applies">({ev.appliesTo})</small>}
                </li>
              )
            })}
          </ul>

          {undatedEvents.length > 0 && (
            <div className="cal__undated">
              <h3>General Academic Rules</h3>
              <ul className="cal__events">
                {undatedEvents.map((ev) => (
                  <li key={ev._id || ev.title + ev.appliesTo}>
                    <span className="tag">{ev.appliesTo}</span>
                    <strong>{ev.title}</strong>
                    <span>{ev.originalDateText || ev.note}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </Spot>
      </Reveal>
    </div>
  )
}

/* ───────────────────────── Shared calculator bits ───────────────────────── */
function Gauge({ value, max = 10 }) {
  const R = 54
  const C = 2 * Math.PI * R
  return (
    <svg className="gauge" viewBox="0 0 140 140" aria-hidden="true">
      <defs>
        <linearGradient id="gg" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#6f9cc6" />
          <stop offset="1" stopColor="#143a5e" />
        </linearGradient>
      </defs>
      <circle cx="70" cy="70" r={R} fill="none" stroke="rgba(169,138,90,.25)" strokeWidth="10" />
      <circle cx="70" cy="70" r={R} fill="none" stroke="url(#gg)" strokeWidth="10" strokeLinecap="round" strokeDasharray={C} strokeDashoffset={C * (1 - Math.min(value / max, 1))} transform="rotate(-90 70 70)" />
    </svg>
  )
}

function Result({ label, value, note, detail }) {
  const shown = useCountUp(value)
  return (
    <div className="result">
      <div className="result__ring">
        <Gauge value={shown} />
        <div className="result__num">
          <small>{label}</small>
          <strong>{shown.toFixed(2)}</strong>
        </div>
      </div>
      <div className="result__text">
        <h3>{note}</h3>
        <p>{detail}</p>
      </div>
    </div>
  )
}

const remark = (v) =>
  v >= 9 ? 'Outstanding work!' : v >= 8 ? 'Excellent' : v >= 7 ? 'Very good' : v >= 6 ? 'Good going' : v >= 5 ? 'Satisfactory' : 'Keep going — you’ve got this'

/* ───────────────────────── SGPA calculator ───────────────────────── */
function Sgpa({ n }) {
  const blank = () => ({ course: '', credit: '', grade: 'O' })
  const [rows, setRows] = useState(() => Array.from({ length: n }, blank))
  const [result, setResult] = useState(null)
  const [error, setError] = useState('')

  const update = (i, k, v) => {
    setRows((r) => r.map((row, idx) => (idx === i ? { ...row, [k]: v } : row)))
    setResult(null)
  }
  const add = () => { setRows((r) => [...r, blank()]); setResult(null) }
  const remove = (i) => { setRows((r) => r.filter((_, idx) => idx !== i)); setResult(null) }

  const calculate = (e) => {
    e.preventDefault()
    let credits = 0
    let points = 0
    rows.forEach((r) => {
      const c = parseFloat(r.credit)
      if (c > 0) { credits += c; points += c * GP[r.grade] }
    })
    if (!credits) return setError('Enter the credits for at least one subject.')
    setError('')
    setResult({ value: points / credits, credits })
  }

  return (
    <div className="calc">
      <Reveal>
        <form className="panel calc__panel" onSubmit={calculate}>
          <div className="formula"><b>SGPA</b> = Σ (Credit × Grade point) ÷ Σ Credit</div>

          <div className="calc__head sgpa-grid"><span>Course</span><span>Credit</span><span>Grade</span><span /></div>
          {rows.map((r, i) => (
            <div className="calc__row sgpa-grid" key={i}>
              <input className="input" placeholder={`Subject ${i + 1}`} value={r.course} onChange={(e) => update(i, 'course', e.target.value)} aria-label={`Course ${i + 1} name`} />
              <input className="input" type="number" min="0" max="10" step="0.5" placeholder="4" value={r.credit} onChange={(e) => update(i, 'credit', e.target.value)} aria-label={`Course ${i + 1} credit`} />
              <select className="select" value={r.grade} onChange={(e) => update(i, 'grade', e.target.value)} aria-label={`Course ${i + 1} grade`}>
                {GRADES.map((g) => <option key={g.g} value={g.g}>{g.g} · {g.p}</option>)}
              </select>
              <button type="button" className="icon-btn" onClick={() => remove(i)} disabled={rows.length === 1} aria-label="Remove subject"><Icon name="minus" size={16} /></button>
            </div>
          ))}

          <div className="calc__actions">
            <button type="button" className="btn btn--ghost btn--sm" onClick={add}><Icon name="plus" size={16} /> Add subject</button>
            <button type="submit" className="btn btn--solid">Calculate</button>
          </div>
          {error && <p className="form-error" role="alert">{error}</p>}
        </form>
      </Reveal>

      <aside className="calc__side">
        {result ? (
          <Result key={result.value + '-' + result.credits} label="SGPA" value={result.value} note={remark(result.value)} detail={`Calculated over ${result.credits} credits.`} />
        ) : (
          <div className="result result--empty">
            <Icon name="calc" size={34} />
            <p>Fill in your credits and grades, then press <strong>Calculate</strong> to see your SGPA.</p>
          </div>
        )}
        <div className="legend">
          <h3>Grade points</h3>
          <ul>{GRADES.map((g) => <li key={g.g}><b>{g.g}</b>{g.p}</li>)}</ul>
        </div>
      </aside>
    </div>
  )
}

/* ───────────────────────── CGPA calculator ───────────────────────── */
function Cgpa({ n }) {
  const [rows, setRows] = useState(() => Array.from({ length: n }, () => ({ sgpa: '', credits: '' })))
  const [result, setResult] = useState(null)
  const [error, setError] = useState('')

  const update = (i, k, v) => {
    setRows((r) => r.map((row, idx) => (idx === i ? { ...row, [k]: v } : row)))
    setResult(null)
  }
  const add = () => { if (rows.length < 8) { setRows((r) => [...r, { sgpa: '', credits: '' }]); setResult(null) } }
  const remove = () => { if (rows.length > 1) { setRows((r) => r.slice(0, -1)); setResult(null) } }

  const calculate = (e) => {
    e.preventDefault()
    const filled = rows.filter((r) => r.sgpa !== '' && !Number.isNaN(parseFloat(r.sgpa)))
    if (!filled.length) return setError('Enter the SGPA for at least one semester.')
    if (filled.some((r) => parseFloat(r.sgpa) < 0 || parseFloat(r.sgpa) > 10)) return setError('SGPA must be between 0 and 10.')
    setError('')
    const weighted = filled.every((r) => parseFloat(r.credits) > 0)
    let value
    if (weighted) {
      const tc = filled.reduce((s, r) => s + parseFloat(r.credits), 0)
      value = filled.reduce((s, r) => s + parseFloat(r.sgpa) * parseFloat(r.credits), 0) / tc
    } else {
      value = filled.reduce((s, r) => s + parseFloat(r.sgpa), 0) / filled.length
    }
    setResult({ value, weighted, count: filled.length })
  }

  return (
    <div className="calc">
      <Reveal>
        <form className="panel calc__panel" onSubmit={calculate}>
          <div className="formula"><b>CGPA</b> = Σ (SGPA × Credits) ÷ Σ Credits <em>(simple average if credits are left blank)</em></div>

          <div className="calc__head cgpa-grid"><span>Semester</span><span>SGPA</span><span>Credits (optional)</span></div>
          {rows.map((r, i) => (
            <div className="calc__row cgpa-grid" key={i}>
              <span className="calc__sem">Semester {i + 1}</span>
              <input className="input" type="number" min="0" max="10" step="0.01" placeholder="8.50" value={r.sgpa} onChange={(e) => update(i, 'sgpa', e.target.value)} aria-label={`Semester ${i + 1} SGPA`} />
              <input className="input" type="number" min="0" step="0.5" placeholder="22" value={r.credits} onChange={(e) => update(i, 'credits', e.target.value)} aria-label={`Semester ${i + 1} credits`} />
            </div>
          ))}

          <div className="calc__actions">
            <div className="stepper">
              <button type="button" className="icon-btn" onClick={remove} disabled={rows.length === 1} aria-label="Remove semester"><Icon name="minus" size={16} /></button>
              <span>{rows.length} sem</span>
              <button type="button" className="icon-btn" onClick={add} disabled={rows.length === 8} aria-label="Add semester"><Icon name="plus" size={16} /></button>
            </div>
            <button type="submit" className="btn btn--solid">Calculate</button>
          </div>
          {error && <p className="form-error" role="alert">{error}</p>}
        </form>
      </Reveal>

      <aside className="calc__side">
        {result ? (
          <Result key={result.value + '-' + result.count} label="CGPA" value={result.value} note={remark(result.value)} detail={result.weighted ? 'Weighted by semester credits.' : 'Simple average of your semester SGPAs.'} />
        ) : (
          <div className="result result--empty">
            <Icon name="calc" size={34} />
            <p>Enter each semester’s SGPA and press <strong>Calculate</strong> to see your CGPA.</p>
          </div>
        )}
      </aside>
    </div>
  )
}
