import { Link } from 'react-router-dom'
import Icon from '../components/Icons.jsx'
import Reveal from '../components/Reveal.jsx'
import Spot from '../components/Spot.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import useAsync from '../hooks/useAsync.js'
import { getNotices } from '../services/data.js'
import { ABOUT, ABOUT_CLOSING, ABOUT_HEADLINE, ABOUT_HIGHLIGHTS, LAST_UPDATED } from '../data/site.js'

const cards = [
  { to: '/academics', icon: 'book', title: 'Academics', items: ['Courses', 'Grade calculator', 'Notes', 'PYQs', 'Yearly calendar'] },
  { to: '/faculty', icon: 'user', title: 'Faculty', items: ['Cabins', 'Department', 'Contact info', 'Timetable'] },
  { to: '/map', icon: 'pin', title: 'Campus Navigation', items: ['Blocks', 'Floors', 'Classrooms', 'Cabins'] },
  { to: '/scholarships', icon: 'cap', title: 'Scholarships', items: ['Government', 'Private', 'Deadline', 'Eligibility'] },
  { to: '/clubs', icon: 'users', title: 'Clubs', items: ['Explore', 'Connect', 'Thrive'] },
  { to: '/sathi', icon: 'bot', title: 'Chatbot', text: 'Got questions? Sathi has answers. Ask Sathi anything, anytime.', accent: true },
]

function formatNoticeDate(d) {
  if (!d) return ''
  try {
    return new Date(d).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' })
  } catch {
    return ''
  }
}

export default function Home() {
  const { isAdmin } = useAuth()
  const { data: notices } = useAsync(getNotices)

  return (
    <>
      {/* ── Hero + Campus Notice Board ────────────────────── */}
      <section className="hero">
        <div className="container hero__inner hero__grid">
          <div className="hero__left">
            <p className="eyebrow hero__eyebrow">BMS College of Engineering</p>
            <h1 className="hero__title">BMSathi</h1>
            <span className="pagehead__rule" aria-hidden="true" />
            <p className="hero__tag">An AI powered one stop platform for everything at BMSCE.</p>
            <div className="hero__cta">
              <Link to="/sathi" className="btn btn--solid">
                Ask Sathi <Icon name="arrow" size={18} />
              </Link>
            </div>
          </div>

          <aside className="notice-board" aria-label="Campus Notice Board">
            <div className="notice-board__head">
              <div className="notice-board__title-wrap">
                <span className="notice-board__dot" aria-hidden="true" />
                <h2>Notice Board</h2>
              </div>
              {isAdmin && (
                <Link to="/admin" className="notice-board__admin-link">
                  + Post Notice
                </Link>
              )}
            </div>

            {notices && notices.length > 0 ? (
              <ul className="notice-board__list">
                {notices.slice(0, 4).map((n) => (
                  <li key={n._id || n.title} className="notice-item">
                    <div className="notice-item__top">
                      <strong>{n.title}</strong>
                      {n.updatedAt && <span className="notice-item__date">{formatNoticeDate(n.updatedAt)}</span>}
                    </div>
                    <p>{n.content}</p>
                    {n.url && n.url !== '#' && n.url !== 'https://bmsce.ac.in/' && (
                      <a href={n.url} target="_blank" rel="noreferrer" className="notice-item__link">
                        View details <Icon name="external" size={12} />
                      </a>
                    )}
                  </li>
                ))}
              </ul>
            ) : (
              <div className="notice-board__empty">
                <p>No campus announcements posted yet.</p>
                <span>Official circulars and admin notices appear here automatically.</span>
              </div>
            )}
          </aside>
        </div>

        <div className="dunes" aria-hidden="true">
          <svg className="dune dune--1" viewBox="0 0 1440 320" preserveAspectRatio="none"><path d="M0,190 C240,110 430,250 720,180 S1200,100 1440,190 V320 H0Z" /></svg>
          <svg className="dune dune--2" viewBox="0 0 1440 320" preserveAspectRatio="none"><path d="M0,235 C210,175 480,300 760,225 S1220,165 1440,245 V320 H0Z" /></svg>
          <svg className="dune dune--3" viewBox="0 0 1440 320" preserveAspectRatio="none"><path d="M0,285 C260,235 520,315 800,275 S1240,235 1440,290 V320 H0Z" /></svg>
        </div>
      </section>

      {/* ── Feature cards ──────────────────────────────────── */}
      <section className="container home-grid">
        {cards.map((c, i) => (
          <Reveal key={c.to} delay={(i % 3) * 110}>
            <Spot as={Link} to={c.to} className={`hcard ${c.accent ? 'hcard--accent' : ''}`}>
              <span className="hcard__num">0{i + 1}</span>
              <span className="hcard__icon">
                <Icon name={c.icon} size={26} />
              </span>
              <h2 className="hcard__title">{c.title}</h2>
              {c.items ? (
                <ul className="hcard__tags">
                  {c.items.map((t) => (
                    <li key={t}>{t}</li>
                  ))}
                </ul>
              ) : (
                <p className="hcard__text">{c.text}</p>
              )}
              <span className="hcard__go">
                Open <Icon name="arrow" size={16} />
              </span>
            </Spot>
          </Reveal>
        ))}
      </section>

      {/* ── About ──────────────────────────────────────────── */}
      <section className="about">
        <div className="container about__inner">
          <Reveal>
            <p className="eyebrow">Who we are</p>
            <h2 className="about__title">About Us</h2>
            <span className="pagehead__rule" aria-hidden="true" />
            <div className="about__stats">
              {ABOUT_HIGHLIGHTS.map((item) => (
                <div className="about__stat" key={item.label}>
                  <strong>{item.value}</strong>
                  <span>{item.label}</span>
                </div>
              ))}
            </div>
          </Reveal>
          <Reveal delay={150} className="about__copy">
            <p className="about__lead">{ABOUT_HEADLINE}</p>
            {ABOUT.map((p) => (
              <p key={p}>{p}</p>
            ))}
            <p className="about__closing">{ABOUT_CLOSING}</p>
          </Reveal>
        </div>
      </section>

      <footer className="foot">
        <div className="container foot__inner">
          <Link to="/" className="brand">
            <span className="brand__text">BMSathi</span>
          </Link>
          <p>
            <Icon name="clock" size={16} /> Last Updated: <strong>{LAST_UPDATED}</strong>
          </p>
        </div>
      </footer>
    </>
  )
}
