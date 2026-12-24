import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import Icon from '../components/Icons.jsx'
import PageHead from '../components/PageHead.jsx'
import Spot from '../components/Spot.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import useAsync from '../hooks/useAsync.js'
import {
  clearDataCache,
  getClubs,
  getMyClubMemberships,
  joinClub,
  leaveClub,
} from '../services/data.js'

const GROUPS = ['All', 'Important', 'Technical', 'Cultural', 'Sports & Outdoors', 'Social & Leadership']

function clubGroup(cat = '') {
  const s = cat.toLowerCase()
  if (/(sport|adventure|outdoor|gaming)/.test(s)) return 'Sports & Outdoors'
  if (/(dance|music|cultural|theatre|fashion|fine arts|literary|debate|quiz|multimedia|kannada)/.test(s)) return 'Cultural'
  if (/(social|community|discipline|mun|model united|alumni|business|management)/.test(s)) return 'Social & Leadership'
  return 'Technical'
}

export default function Clubs() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const { data: clubs, error } = useAsync(getClubs)
  const [group, setGroup] = useState('All')
  const [q, setQ] = useState('')
  const [joinedIds, setJoinedIds] = useState([])
  const [busyId, setBusyId] = useState(null)
  const [notice, setNotice] = useState('')

  useEffect(() => {
    if (!user) return
    let active = true
    getMyClubMemberships()
      .then((ids) => {
        if (active) setJoinedIds(ids.map(Number))
      })
      .catch(() => {})
    return () => { active = false }
  }, [user])

  const activeJoinedIds = user ? joinedIds : []

  const list = useMemo(() => {
    const term = q.trim().toLowerCase()
    return (clubs || []).filter((c) => {
      if (group === 'Important' && String(c.priority || '').toLowerCase() !== 'important') return false
      if (group !== 'All' && group !== 'Important' && clubGroup(c.category) !== group) return false
      if (!term) return true
      return `${c.name} ${c.category} ${c.description} ${c.activities || ''} ${c.priority || ''}`.toLowerCase().includes(term)
    })
  }, [clubs, group, q])

  const toggleJoin = async (club) => {
    if (!user) {
      navigate('/login', { state: { from: { pathname: '/clubs' } } })
      return
    }
    const id = Number(club.id ?? club._id)
    const isJoined = activeJoinedIds.includes(id)
    setBusyId(id)
    setNotice('')
    try {
      if (isJoined) {
        await leaveClub(id)
        setJoinedIds((prev) => prev.filter((x) => x !== id))
        setNotice(`Removed join request for ${club.name}.`)
      } else {
        await joinClub(id, 'Interested in joining via BMSathi portal')
        setJoinedIds((prev) => [...prev, id])
        setNotice(`Join request saved for ${club.name} in MySQL.`)
      }
      clearDataCache()
    } catch (err) {
      setNotice(err.message || 'Could not update membership.')
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="container page-section">
      <PageHead eyebrow="Community" title="Clubs" sub="Explore 50+ student clubs at BMSCE — view details, request to join, and follow official pages." />

      <div className="toolbar">
        <div className="chips" role="group" aria-label="Filter clubs by category">
          {GROUPS.map((g) => (
            <button key={g} className={`chip ${group === g ? 'is-active' : ''}`} onClick={() => setGroup(g)}>
              {g}
            </button>
          ))}
        </div>
        <label className="search">
          <Icon name="search" size={18} />
          <input
            className="input input--pill"
            type="search"
            placeholder="Search clubs"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            aria-label="Search clubs"
          />
        </label>
      </div>

      {notice && <p className="form-ok" role="status">{notice}</p>}
      {error && <p className="form-error">Could not load clubs: {error}</p>}
      {!clubs && !error ? (
        <p className="count">Loading clubs…</p>
      ) : (
        <p className="count">{list.length} {list.length === 1 ? 'club' : 'clubs'}</p>
      )}

      <div className="club-grid">
        {list.map((c) => {
          const cid = Number(c.id ?? c._id)
          const hasLink = Boolean(c.instagramLink) && c.instagramLink.startsWith('http')
          const isJoined = activeJoinedIds.includes(cid)
          return (
            <Spot key={cid || c.name} className="ccard">
              <div className="ccard__head">
                <span className="ccard__badge">
                  <Icon name={c.icon || 'users'} size={20} />
                </span>
                <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', justifyContent: 'flex-end' }}>
                  {String(c.priority || '').toLowerCase() === 'important' && (
                    <span className="tag">Important</span>
                  )}
                  {c.category && <span className="tag">{c.category}</span>}
                </div>
              </div>
              <h2 className="ccard__name">{c.name}</h2>
              <p className="ccard__desc">{c.description}</p>
              {c.reviewNotes && (
                <p className="count" style={{ margin: '0 0 8px', fontSize: '0.82rem' }}>
                  Note: {c.reviewNotes}
                </p>
              )}
              {c.coordinators?.length > 0 && (
                <p className="count" style={{ margin: '0 0 8px' }}>
                  Coordinator: {c.coordinators.map((x) => x.name).join(', ')}
                </p>
              )}
              {c.announcements?.length > 0 && (
                <p className="count" style={{ margin: '0 0 8px' }}>
                  Latest: <strong>{c.announcements[0].title}</strong>
                </p>
              )}
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center', marginTop: 'auto' }}>
                <button
                  type="button"
                  className={`btn ${isJoined ? 'btn--ghost' : 'btn--solid'} btn--sm`}
                  disabled={busyId === cid}
                  onClick={() => toggleJoin(c)}
                >
                  {busyId === cid ? 'Saving…' : isJoined ? 'Requested ✓' : 'Request to Join'}
                </button>
                {hasLink && (
                  <a className="btn btn--ghost btn--sm" href={c.instagramLink} target="_blank" rel="noreferrer">
                    Explore <Icon name="external" size={15} />
                  </a>
                )}
              </div>
            </Spot>
          )
        })}
      </div>

      {clubs && list.length === 0 && (
        <div className="empty">
          <Icon name="users" size={30} />
          <p>No clubs match “{q}”.</p>
        </div>
      )}
    </div>
  )
}
