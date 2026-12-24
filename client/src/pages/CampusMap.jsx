import { useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import Icon from '../components/Icons.jsx'
import FloorPlan from '../components/FloorPlan.jsx'
import PageHead from '../components/PageHead.jsx'
import Reveal from '../components/Reveal.jsx'
import useAsync from '../hooks/useAsync.js'
import { getFaculty, getNavigationBundle, searchNavigation } from '../services/data.js'

const PLACE = 'BMS College of Engineering, Bull Temple Road, Basavanagudi, Bengaluru'
const LIVE_MAP = `https://www.google.com/maps?q=${encodeURIComponent(PLACE)}&output=embed`
const OPEN_MAP = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(PLACE)}`

export default function CampusMap() {
  const [searchParams] = useSearchParams()
  const { data: bundle, error } = useAsync(getNavigationBundle)
  const { data: facData } = useAsync(getFaculty)

  return (
    <div className="container page-section">
      <PageHead
        eyebrow="Navigation"
        title="Campus Map"
        sub="Explore BMS College of Engineering — switch between PJ Block (Ground + 7 floors) and PG Block (5 floors), search rooms & cabins, and browse campus facilities."
      />
      {error && <p className="form-error">Could not load floor maps from MySQL: {error}</p>}
      {bundle && bundle.floors?.length > 0 ? (
        <MapView
          key={`${searchParams.get('block') || ''}-${searchParams.get('floor') || ''}-${searchParams.get('room') || ''}`}
          blocks={bundle.blocks || []}
          facilities={bundle.facilities || []}
          floors={bundle.floors || []}
          faculty={facData?.faculty || []}
        />
      ) : (
        !error && <p className="count">Loading floor maps from MySQL…</p>
      )}
    </div>
  )
}

function MapView({ blocks, facilities, floors, faculty }) {
  const [searchParams, setSearchParams] = useSearchParams()
  const blockParam = searchParams.get('block')
  const floorParam = searchParams.get('floor')
  const roomParam = searchParams.get('room')

  const availableBlocks = useMemo(() => {
    if (blocks.length > 0) return blocks
    return [
      { blockKey: 'pj-block', blockName: 'PJ Block (Platinum Jubilee Block)', totalFloors: 7, isSchematic: true },
      { blockKey: 'pg-block', blockName: 'PG Block', totalFloors: 5, isSchematic: true },
    ]
  }, [blocks])

  const initialBlock = useMemo(() => {
    if (blockParam) {
      const hit = availableBlocks.find((b) => b.blockKey.toLowerCase() === blockParam.toLowerCase())
      if (hit) return hit.blockKey
    }
    if (floorParam) {
      const fHit = floors.find((f) => f.floorKey.toLowerCase() === floorParam.toLowerCase())
      if (fHit?.blockId) return fHit.blockId
    }
    return availableBlocks[0]?.blockKey || 'pj-block'
  }, [availableBlocks, blockParam, floorParam, floors])

  const [blockKey, setBlockKey] = useState(initialBlock)
  const blockFloors = useMemo(
    () => floors.filter((f) => (f.blockId || 'pj-block') === blockKey),
    [floors, blockKey],
  )

  const [floorKey, setFloorKey] = useState(() => {
    if (floorParam) {
      const hit = floors.find((f) => f.floorKey.toLowerCase() === floorParam.toLowerCase())
      if (hit) return hit.floorKey
    }
    return blockFloors[0]?.floorKey || floors[0]?.floorKey || 'Ground'
  })

  const [selectedRoomId, setSelectedRoomId] = useState(roomParam || '')
  const [highlightedIds, setHighlightedIds] = useState(() => (roomParam ? [roomParam] : []))
  const [liveTheme, setLiveTheme] = useState('light')

  const [searchQ, setSearchQ] = useState('')
  const [searchMatches, setSearchMatches] = useState([])
  const [searching, setSearching] = useState(false)
  const [searched, setSearched] = useState(false)

  const activeBlock = availableBlocks.find((b) => b.blockKey === blockKey) || availableBlocks[0]
  const floor = blockFloors.find((f) => f.floorKey === floorKey) || blockFloors[0] || floors[0]
  const selectedRoom = (floor?.rooms || []).find((r) => r.id === selectedRoomId) || null

  const floorCabins = useMemo(() => {
    if (!floor || !selectedRoom) return []
    const isStaffSpace =
      selectedRoom.type === 'cabin' || /\b(staff|hod|dean|research)\b/i.test(selectedRoom.label || '')
    if (!isStaffSpace) return []
    const isPj = blockKey === 'pj-block'
    return faculty
      .filter((f) => {
        const b = String(f.building || '').toLowerCase()
        const matchBlock = isPj ? b.includes('pj') : b.includes('pg')
        return matchBlock && Number(f.floor) === Number(floor.floorNumber) && f.cabin
      })
      .sort((a, b) => String(a.cabin).localeCompare(String(b.cabin)))
  }, [faculty, floor, selectedRoom, blockKey])

  const switchBlock = (nextBlockKey) => {
    setBlockKey(nextBlockKey)
    const nextFloors = floors.filter((f) => (f.blockId || 'pj-block') === nextBlockKey)
    setFloorKey(nextFloors[0]?.floorKey || '')
    setSelectedRoomId('')
    setHighlightedIds([])
    if (blockParam || floorParam || roomParam) setSearchParams({})
  }

  const switchFloor = (key) => {
    setFloorKey(key)
    setSelectedRoomId('')
    setHighlightedIds([])
    if (blockParam || floorParam || roomParam) setSearchParams({})
  }

  const pickRoom = (room) => {
    if (selectedRoomId === room.id) {
      setSelectedRoomId('')
      setHighlightedIds([])
    } else {
      setSelectedRoomId(room.id)
      setHighlightedIds([room.id])
    }
  }

  const runSearch = async (e) => {
    e.preventDefault()
    const q = searchQ.trim()
    if (!q) {
      setSearchMatches([])
      setSearched(false)
      return
    }
    setSearching(true)
    setSearched(true)
    try {
      const hits = await searchNavigation(q)
      setSearchMatches(hits)
    } catch {
      setSearchMatches([])
    } finally {
      setSearching(false)
    }
  }

  const jumpToMatch = (m) => {
    const targetBlock = m.blockId || 'pj-block'
    setBlockKey(targetBlock)
    setFloorKey(m.floorKey)
    setSelectedRoomId(m.roomId)
    setHighlightedIds([m.roomId])
  }

  return (
    <>
      {/* ── Live College Map ── */}
      <Reveal>
        <div className={`live-map ${liveTheme === 'dark' ? 'is-dark' : ''}`}>
          <iframe
            title="Live map of BMS College of Engineering"
            src={LIVE_MAP}
            loading="lazy"
            referrerPolicy="no-referrer-when-downgrade"
            allowFullScreen
          />
          <div className="live-map__bar">
            <span><Icon name="pin" size={15} /> Live map · BMS College of Engineering</span>
            <div className="live-map__actions">
              <button
                type="button"
                className="map-theme-toggle"
                onClick={() => setLiveTheme((t) => (t === 'light' ? 'dark' : 'light'))}
                aria-label={`Switch live map to ${liveTheme === 'light' ? 'dark' : 'light'} theme`}
              >
                <span className={`map-theme-toggle__dot ${liveTheme === 'dark' ? 'is-dark' : ''}`} />
                {liveTheme === 'light' ? 'Light Map' : 'Dark Map'}
              </button>
              <a href={OPEN_MAP} target="_blank" rel="noreferrer">
                Open in Google Maps <Icon name="external" size={14} />
              </a>
            </div>
          </div>
        </div>
      </Reveal>

      {/* ── Location Search ── */}
      <Reveal delay={40}>
        <section className="panel" style={{ marginTop: 22 }}>
          <form className="toolbar" style={{ marginBottom: searchMatches.length || searched ? 14 : 0 }} onSubmit={runSearch}>
            <label className="search" style={{ flex: 1 }}>
              <Icon name="search" size={18} />
              <input
                className="input input--pill"
                type="search"
                placeholder="Search classrooms, labs, faculty cabins, seminar halls, accounts…"
                value={searchQ}
                onChange={(e) => setSearchQ(e.target.value)}
              />
            </label>
            <button type="submit" className="btn btn--solid btn--sm" disabled={searching}>
              {searching ? 'Searching…' : 'Search Map'}
            </button>
            {searched && (
              <button
                type="button"
                className="btn btn--ghost btn--sm"
                onClick={() => { setSearchQ(''); setSearchMatches([]); setSearched(false) }}
              >
                Clear
              </button>
            )}
          </form>

          {searched && searchMatches.length === 0 && !searching && (
            <p className="count" style={{ margin: 0 }}>No verified room or cabin matches “{searchQ}”.</p>
          )}

          {searchMatches.length > 0 && (
            <div className="chips" style={{ flexWrap: 'wrap' }}>
              {searchMatches.slice(0, 12).map((m, i) => (
                <button
                  key={`${m.floorKey}-${m.roomId}-${i}`}
                  type="button"
                  className="chip"
                  onClick={() => jumpToMatch(m)}
                >
                  <Icon name="pin" size={13} /> {m.note || `${m.label}`} · {m.floorName} ({m.blockId === 'pg-block' ? 'PG' : 'PJ'})
                </button>
              ))}
            </div>
          )}
        </section>
      </Reveal>

      {/* ── Interactive Block & Floor Plan ── */}
      <Reveal delay={80}>
        <section className="block-card block-card--map">
          <div className="block-card__head">
            <div>
              <div className="chips" role="tablist" aria-label="Choose building block" style={{ marginBottom: 12 }}>
                {availableBlocks.map((b) => (
                  <button
                    key={b.blockKey}
                    role="tab"
                    aria-selected={b.blockKey === blockKey}
                    className={`chip ${b.blockKey === blockKey ? 'is-active' : ''}`}
                    onClick={() => switchBlock(b.blockKey)}
                  >
                    {b.blockKey === 'pj-block' ? 'PJ Block (7 Floors + Ground)' : 'PG Block (5 Floors)'}
                  </button>
                ))}
              </div>
              <h2 className="map-heading">
                {activeBlock?.blockName} · {floor?.floorName}
              </h2>
            </div>
            <span className="tag" style={{ alignSelf: 'flex-start' }}>
              {floor?.isSchematic ? 'Schematic Layout' : 'Verified Plan'}
            </span>
          </div>

          <div className="chips" role="tablist" aria-label="Choose floor" style={{ marginTop: 18 }}>
            {blockFloors.map((f) => (
              <button
                key={f.floorKey}
                role="tab"
                aria-selected={f.floorKey === floor?.floorKey}
                className={`chip ${f.floorKey === floor?.floorKey ? 'is-active' : ''}`}
                onClick={() => switchFloor(f.floorKey)}
              >
                {f.floorKey.replace('PG-', '') === 'Ground' ? 'Ground' : `${f.floorName}`}
              </button>
            ))}
          </div>

          <div className="block-card__dept">
            <Icon name="layers" size={18} />
            <span>{floor?.department || 'No verified department mapping listed.'}</span>
          </div>

          {floor?.planNote && (
            <p className="count" style={{ margin: '8px 0 14px' }}>
              <strong>Note:</strong> {floor.planNote}
            </p>
          )}

          {floor && (floor.rooms?.length > 0 || floor.mode !== 'empty') ? (
            <FloorPlan
              key={floor.floorKey}
              floor={floor}
              theme="light"
              selectedRoomId={selectedRoomId}
              highlightedIds={highlightedIds}
              onSelectRoom={pickRoom}
            />
          ) : (
            <div className="empty" style={{ marginTop: 16 }}>
              <Icon name="layers" size={32} />
              <p>
                <strong>Schematic Placeholder — {floor?.floorName} ({activeBlock?.blockName})</strong>
              </p>
              <p className="count" style={{ maxWidth: 540, margin: '6px auto 0' }}>
                Official floor plans for {activeBlock?.blockName} were not provided in the source documents.
                No classroom positions are fabricated. Administrators can add verified rooms through{' '}
                <strong>Admin Console → Campus Map</strong>.
              </p>
            </div>
          )}

          {selectedRoom && (
            <div className="room-inspector" role="region" aria-label="Selected room">
              <div className="room-inspector__info">
                <h3>{selectedRoom.label}</h3>
                <p>
                  {activeBlock?.blockName} · {floor.floorName}
                  {selectedRoom.roomNo ? ` · Ref: ${selectedRoom.roomNo}` : ''}
                  {selectedRoom.type ? ` · Type: ${selectedRoom.type}` : ''}
                  {selectedRoom.verificationStatus ? ` · ${selectedRoom.verificationStatus}` : ''}
                </p>
                {selectedRoom.details && (
                  <p className="count" style={{ margin: '6px 0 0' }}>{selectedRoom.details}</p>
                )}
                {floorCabins.length > 0 && (
                  <div className="room-inspector__cabins">
                    {floorCabins.map((f) => (
                      <span key={f._id || f.id} className="room-cabin-pill">
                        <strong>{f.cabin}</strong> · {f.name}
                      </span>
                    ))}
                  </div>
                )}
              </div>
              <button
                type="button"
                className="btn btn--ghost btn--sm"
                onClick={() => {
                  setSelectedRoomId('')
                  setHighlightedIds([])
                }}
              >
                Clear
              </button>
            </div>
          )}
        </section>
      </Reveal>

      {/* ── Campus Facilities Directory (MySQL) ── */}
      {facilities.length > 0 && (
        <Reveal delay={110}>
          <section className="panel" style={{ marginTop: 26 }}>
            <h2 className="panel__title">Campus Facilities Directory</h2>
            <p className="count" style={{ marginTop: 0 }}>
              Loaded directly from MySQL. Unverified locations are labelled honestly and can be updated by Admins.
            </p>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Facility</th>
                    <th>Category</th>
                    <th>Location</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {facilities.map((fac) => (
                    <tr key={fac.id || fac.name}>
                      <td><strong>{fac.name}</strong>{fac.description ? <div className="count" style={{ margin: '2px 0 0' }}>{fac.description}</div> : null}</td>
                      <td>{fac.category}</td>
                      <td>{fac.locationText || 'Pending verification'}</td>
                      <td><span className="tag">{fac.verificationStatus || 'Pending'}</span></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
        </Reveal>
      )}
    </>
  )
}
