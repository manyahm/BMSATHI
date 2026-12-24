import { useEffect, useState } from 'react'
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom'
import Icon from './Icons.jsx'
import { useAuth } from '../context/AuthContext.jsx'

const links = [
  { to: '/academics', label: 'Academic' },
  { to: '/faculty', label: 'Faculty' },
  { to: '/map', label: 'Map' },
  { to: '/scholarships', label: 'Scholarships' },
  { to: '/clubs', label: 'Clubs' },
]

export function Brand({ to = '/' }) {
  return (
    <Link to={to} className="brand" aria-label="BMSathi home">
      <span className="brand__text">BMSathi</span>
    </Link>
  )
}

export default function Navbar() {
  const { user, isAdmin, logout } = useAuth()
  const [open, setOpen] = useState(false)
  const [scrolled, setScrolled] = useState(false)
  const { pathname } = useLocation()
  const navigate = useNavigate()

  const mobileLinks = [
    { to: '/', label: 'Dashboard', end: true },
    ...links,
    { to: '/sathi', label: 'Sathi' },
    ...(user ? [{ to: '/profile', label: 'Profile' }] : []),
    ...(isAdmin ? [{ to: '/admin', label: 'Admin' }] : []),
  ]

  useEffect(() => setOpen(false), [pathname])

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 8)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  useEffect(() => {
    if (!open) return
    const onKey = (e) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [open])

  const handleLogout = () => {
    logout()
    navigate('/')
  }

  return (
    <header className={`nav ${scrolled ? 'is-scrolled' : ''} ${open ? 'is-open' : ''}`}>
      <div className="nav__inner">
        <button
          className="nav__burger"
          aria-label={open ? 'Close menu' : 'Open menu'}
          aria-expanded={open}
          onClick={() => setOpen((v) => !v)}
        >
          <span />
          <span />
          <span />
        </button>

        <Brand />

        <nav className="nav__links" aria-label="Main">
          {links.map((l) => (
            <NavLink key={l.to} to={l.to} className="nav__link">
              {l.label}
            </NavLink>
          ))}
          {isAdmin && (
            <NavLink to="/admin" className="nav__link">
              Admin
            </NavLink>
          )}
        </nav>

        <div className="nav__right">
          <NavLink to="/sathi" className="nav__sathi">
            <Icon name="sparkle" size={16} />
            Sathi
          </NavLink>

          {user ? (
            <div className="nav__user">
              <span className={`role-pill role-pill--${user.role}`}>
                {user.role === 'admin' ? 'Admin' : 'Student'}
              </span>
              <Link to="/profile" className="nav__uname" title="View & edit profile">{user.name.split(' ')[0]}</Link>
              <button type="button" className="btn btn--ghost btn--sm" onClick={handleLogout}>
                Logout
              </button>
            </div>
          ) : (
            <Link to="/login" className="btn btn--solid btn--sm">
              Login
            </Link>
          )}
        </div>
      </div>

      <div className="nav__drawer" aria-hidden={!open}>
        <ul>
          {mobileLinks.map((l, i) => (
            <li key={l.to} style={{ '--i': i }}>
              <NavLink to={l.to} end={l.end} className="drawer__link" tabIndex={open ? 0 : -1}>
                <span className="drawer__num">0{i + 1}</span>
                {l.label}
                <Icon name="arrow" size={18} />
              </NavLink>
            </li>
          ))}
        </ul>
      </div>
      <button className="nav__scrim" aria-hidden="true" tabIndex={-1} onClick={() => setOpen(false)} />
    </header>
  )
}
