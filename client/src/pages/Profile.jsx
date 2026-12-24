import { useState } from 'react'
import { Link } from 'react-router-dom'
import Icon from '../components/Icons.jsx'
import PageHead from '../components/PageHead.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import useAsync from '../hooks/useAsync.js'
import { getDepartments } from '../services/data.js'

export default function Profile() {
  const { user, updateProfile, logout } = useAuth()
  const { data: departments } = useAsync(getDepartments)
  const [form, setForm] = useState({
    name: user?.name || '',
    department: user?.department || '',
    semester: user?.semester ?? '',
    usn: user?.usn || '',
    bio: user?.bio || '',
  })
  const [saving, setSaving] = useState(false)
  const [ok, setOk] = useState('')
  const [err, setErr] = useState('')

  const handleSubmit = async (e) => {
    e.preventDefault()
    setOk('')
    setErr('')
    if (!form.name.trim() || form.name.trim().length < 2) {
      return setErr('Name must be at least 2 characters.')
    }
    setSaving(true)
    try {
      await updateProfile({
        name: form.name.trim(),
        department: form.department,
        semester: form.semester === '' ? null : Number(form.semester),
        usn: form.usn.trim(),
        bio: form.bio.trim(),
      })
      setOk('Profile saved to MySQL.')
    } catch (error) {
      setErr(error.message || 'Failed to update profile.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="container page-section">
      <PageHead
        eyebrow="Account"
        title="My Profile"
        sub={`Signed in as ${user?.email} (${user?.role}). Changes are persisted directly in MySQL.`}
      />

      <div className="two-col">
        <form className="panel admin-form" onSubmit={handleSubmit}>
          <h2 className="panel__title">Edit Profile Details</h2>
          <label className="field">
            <span>Full Name</span>
            <input
              className="input"
              required
              value={form.name}
              onChange={(e) => setForm({ ...form, name: e.target.value })}
            />
          </label>
          <label className="field">
            <span>Email (read-only)</span>
            <input className="input" value={user?.email || ''} disabled />
          </label>
          <label className="field">
            <span>Department</span>
            <select
              className="select"
              value={form.department}
              onChange={(e) => setForm({ ...form, department: e.target.value })}
            >
              <option value="">Select department</option>
              {(departments || []).map((d) => (
                <option key={d.id || d.code} value={d.name}>{d.name}</option>
              ))}
            </select>
          </label>
          <div className="login__two">
            <label className="field">
              <span>Semester</span>
              <select
                className="select"
                value={form.semester}
                onChange={(e) => setForm({ ...form, semester: e.target.value })}
              >
                <option value="">Not set</option>
                {[1, 2, 3, 4, 5, 6, 7, 8].map((s) => (
                  <option key={s} value={s}>Semester {s}</option>
                ))}
              </select>
            </label>
            <label className="field">
              <span>USN (optional)</span>
              <input
                className="input"
                placeholder="e.g. 1BM24CS001"
                value={form.usn}
                onChange={(e) => setForm({ ...form, usn: e.target.value })}
              />
            </label>
          </div>
          <label className="field">
            <span>Short Bio</span>
            <textarea
              className="input"
              rows={3}
              placeholder="Interests, clubs, or notes…"
              value={form.bio}
              onChange={(e) => setForm({ ...form, bio: e.target.value })}
            />
          </label>

          {err && <p className="form-error" role="alert">{err}</p>}
          {ok && <p className="form-ok" role="status"><Icon name="check" size={16} /> {ok}</p>}

          <div className="calc__actions">
            <button type="submit" className="btn btn--solid btn--sm" disabled={saving}>
              {saving ? 'Saving…' : 'Save Profile'}
            </button>
            <button type="button" className="btn btn--ghost btn--sm" onClick={logout}>
              Logout
            </button>
          </div>
        </form>

        <div className="panel">
          <h2 className="panel__title">Account Summary</h2>
          <p className="count" style={{ marginTop: 0 }}>
            Role: <span className={`role-pill role-pill--${user?.role}`}>{user?.role}</span>
          </p>
          <p className="count">Member email: <strong>{user?.email}</strong></p>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginTop: 18 }}>
            <Link to="/sathi" className="btn btn--solid btn--sm">
              Open Sathi AI <Icon name="arrow" size={15} />
            </Link>
            <Link to="/map" className="btn btn--ghost btn--sm">
              Explore Campus Map <Icon name="pin" size={15} />
            </Link>
            {user?.role === 'admin' && (
              <Link to="/admin" className="btn btn--ghost btn--sm">
                Open Admin Console <Icon name="arrow" size={15} />
              </Link>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
