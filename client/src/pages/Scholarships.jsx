import { useMemo, useState } from 'react'
import Icon from '../components/Icons.jsx'
import PageHead from '../components/PageHead.jsx'
import Spot from '../components/Spot.jsx'
import useAsync from '../hooks/useAsync.js'
import { getScholarships } from '../services/data.js'

const DAY = 864e5

function computeStatus(s) {
  if (s.status) return s.status
  if (s.parsedDeadline) {
    const left = Math.ceil((new Date(`${s.parsedDeadline}T23:59:59`) - new Date()) / DAY)
    if (left < 0) return 'closed'
    if (left <= 30) return 'closing-soon'
  }
  return 'open'
}

function daysLeft(iso) {
  if (!iso) return null
  return Math.ceil((new Date(`${iso}T23:59:59`) - new Date()) / DAY)
}

export default function Scholarships() {
  const { data: scholarships, error } = useAsync(getScholarships)
  const [type, setType] = useState('all')
  const [soon, setSoon] = useState(false)
  const [q, setQ] = useState('')

  const list = useMemo(() => {
    const term = q.trim().toLowerCase()
    return (scholarships || [])
      .map((s) => ({
        ...s,
        computedStatus: computeStatus(s),
        left: daysLeft(s.parsedDeadline),
      }))
      .filter((s) => {
        if (type !== 'all' && s.type !== type) return false
        if (soon && s.computedStatus !== 'closing-soon') return false
        if (term) {
          const hay = `${s.name} ${s.provider} ${s.eligibility} ${s.amount} ${s.eligibleCategory}`.toLowerCase()
          if (!hay.includes(term)) return false
        }
        return true
      })
      .sort((a, b) => {
        const rank = { 'closing-soon': 0, open: 1, 'check-portal': 2, closed: 3 }
        return (rank[a.computedStatus] ?? 2) - (rank[b.computedStatus] ?? 2)
      })
  }, [scholarships, type, soon, q])

  return (
    <div className="container page-section">
      <PageHead eyebrow="Funding" title="Scholarships" sub="50 government and private scholarships with eligibility, benefits, and official application links." />

      <div className="toolbar">
        <div className="chips" role="group" aria-label="Filters">
          <span className="toolbar__label">Filters</span>
          <button className={`chip ${type === 'all' ? 'is-active' : ''}`} onClick={() => setType('all')}>All</button>
          <button className={`chip ${type === 'government' ? 'is-active' : ''}`} onClick={() => setType(type === 'government' ? 'all' : 'government')}>Government</button>
          <button className={`chip ${type === 'private' ? 'is-active' : ''}`} onClick={() => setType(type === 'private' ? 'all' : 'private')}>Private</button>
          <button className={`chip ${soon ? 'is-active' : ''}`} aria-pressed={soon} onClick={() => setSoon((v) => !v)}>
            <Icon name="clock" size={15} /> Closing Soon
          </button>
        </div>

        <label className="search">
          <Icon name="search" size={18} />
          <input
            className="input input--pill"
            type="search"
            placeholder="Search scholarship or provider"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            aria-label="Search scholarships"
          />
        </label>
      </div>

      {error && <p className="form-error">Could not load scholarships: {error}</p>}
      {!scholarships && !error ? (
        <p className="count">Loading scholarships…</p>
      ) : (
        <p className="count">{list.length} {list.length === 1 ? 'scholarship' : 'scholarships'}</p>
      )}

      <div className="sch-grid">
        {list.map((s) => {
          const closed = s.computedStatus === 'closed'
          const closing = s.computedStatus === 'closing-soon'
          const applyUrl = s.applicationLink && s.applicationLink.startsWith('http') ? s.applicationLink : null
          const notifUrl = s.notificationLink && s.notificationLink.startsWith('http') ? s.notificationLink : null
          return (
            <Spot key={s._id || s.name} as="article" className={`scard ${closed ? 'is-closed' : ''}`}>
              <div className="scard__top">
                <span className={`tag tag--${s.type}`}>{s.type === 'government' ? 'Government' : 'Private'}</span>
                {s.priorityTier && <span className="tag">{s.priorityTier.split('–')[0].trim()}</span>}
                {closing && (
                  <span className="badge badge--soon">
                    <i /> Closing soon{s.left !== null ? ` · ${s.left === 0 ? 'today' : `${s.left}d left`}` : ''}
                  </span>
                )}
                {closed && <span className="badge">Closed</span>}
              </div>

              <h2 className="scard__name">{s.name}</h2>
              {s.provider && <p className="scard__provider">{s.provider}</p>}

              <dl className="scard__meta">
                {s.amount && <div><dt>Benefits / Amount</dt><dd><strong>{s.amount}</strong></dd></div>}
                <div><dt>Last date</dt><dd>{s.lastDate || 'Check portal'}</dd></div>
                {s.eligibility && <div><dt>Eligibility</dt><dd>{s.eligibility}</dd></div>}
                {s.incomeLimit && <div><dt>Income limit</dt><dd>{s.incomeLimit}</dd></div>}
                {s.documents?.length > 0 && (
                  <div>
                    <dt>Documents</dt>
                    <dd><ul className="doclist">{s.documents.map((d) => <li key={d}>{d}</li>)}</ul></dd>
                  </div>
                )}
              </dl>

              <div className="scard__links">
                {applyUrl && (
                  <a className="btn btn--solid btn--sm" href={applyUrl} target="_blank" rel="noreferrer">
                    Apply Link <Icon name="external" size={15} />
                  </a>
                )}
                {notifUrl && notifUrl !== applyUrl && (
                  <a className="btn btn--ghost btn--sm" href={notifUrl} target="_blank" rel="noreferrer">
                    Notification <Icon name="external" size={14} />
                  </a>
                )}
              </div>
            </Spot>
          )
        })}
      </div>

      {scholarships && list.length === 0 && (
        <div className="empty">
          <Icon name="cap" size={30} />
          <p>Nothing matches these filters right now.</p>
        </div>
      )}
    </div>
  )
}
