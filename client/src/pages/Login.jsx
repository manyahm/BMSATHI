import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import Icon from '../components/Icons.jsx'
import { Brand } from '../components/Navbar.jsx'
import { useAuth } from '../context/AuthContext.jsx'

export default function Login() {
  const navigate = useNavigate()
  const location = useLocation()
  const { user: currentUser, login, register } = useAuth()
  const [mode, setMode] = useState('login')
  const [show, setShow] = useState(false)
  const [asAdmin, setAsAdmin] = useState(false)
  const [form, setForm] = useState({
    email: '',
    password: '',
    confirm: '',
    adminCode: '',
  })
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [done, setDone] = useState(false)

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }))

  const submit = async (e) => {
    e.preventDefault()
    setError('')
    const email = form.email.trim().toLowerCase()
    if (!email || !email.includes('@')) {
      return setError('Please enter a valid email address.')
    }
    if (form.password.length < 6) {
      return setError('Password must be at least 6 characters.')
    }
    if (mode === 'register' && form.password !== form.confirm) {
      return setError('Passwords do not match.')
    }

    setSubmitting(true)
    try {
      const user =
        mode === 'login'
          ? await login({ email, password: form.password })
          : await register({
              email,
              password: form.password,
              adminCode: asAdmin ? form.adminCode.trim() : '',
            })

      setDone(true)
      const redirectTo = location.state?.from?.pathname
      setTimeout(() => {
        navigate(redirectTo && redirectTo !== '/login' ? redirectTo : user?.role === 'admin' ? '/admin' : '/')
      }, 650)
    } catch (err) {
      setError(err.message || 'Authentication failed.')
    } finally {
      setSubmitting(false)
    }
  }

  if (currentUser && !done) {
    return <Navigate to={currentUser.role === 'admin' ? '/admin' : '/'} replace />
  }

  return (
    <div className="login page">
      <header className="login__top">
        <Brand />
        <Link to="/" className="btn btn--ghost btn--sm">
          <Icon name="arrowLeft" size={16} /> Back to Home
        </Link>
      </header>

      <div className="login__body">
        <aside className="login__art" aria-hidden="true">
          <div className="login__photo" />
          <div className="login__quote login__quote--sky">
            <h2>Your Campus Companion – Making Campus Life Smarter and Easier.</h2>
          </div>
        </aside>

        <section className="login__card">
          <div className="tabs" role="tablist" data-active={mode}>
            <span className="tabs__thumb" aria-hidden="true" />
            <button
              role="tab"
              aria-selected={mode === 'login'}
              className={mode === 'login' ? 'is-active' : ''}
              onClick={() => { setMode('login'); setError('') }}
            >
              Log In
            </button>
            <button
              role="tab"
              aria-selected={mode === 'register'}
              className={mode === 'register' ? 'is-active' : ''}
              onClick={() => { setMode('register'); setError('') }}
            >
              Register
            </button>
          </div>

          <h1 className="login__title">{mode === 'login' ? 'Welcome back' : 'Join BMSathi'}</h1>
          <p className="login__sub">
            {mode === 'login'
              ? 'Sign in with your college email and password.'
              : 'Create your account to continue.'}
          </p>

          <form onSubmit={submit} className="login__form" noValidate>
            <label className="field">
              <span>Email</span>
              <div className="input-icon">
                <Icon name="mail" size={18} />
                <input
                  className="input"
                  type="email"
                  placeholder="Enter your email"
                  value={form.email}
                  onChange={set('email')}
                  autoComplete="email"
                />
              </div>
            </label>

            <label className="field">
              <span>Password</span>
              <div className="input-icon">
                <Icon name="lock" size={18} />
                <input
                  className="input"
                  type={show ? 'text' : 'password'}
                  placeholder="••••••••"
                  value={form.password}
                  onChange={set('password')}
                  autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                />
                <button
                  type="button"
                  className="input-icon__btn"
                  onClick={() => setShow((s) => !s)}
                  aria-label={show ? 'Hide password' : 'Show password'}
                >
                  <Icon name={show ? 'eyeOff' : 'eye'} size={18} />
                </button>
              </div>
            </label>

            {mode === 'register' && (
              <>
                <label className="field fade-in">
                  <span>Confirm password</span>
                  <div className="input-icon">
                    <Icon name="lock" size={18} />
                    <input
                      className="input"
                      type={show ? 'text' : 'password'}
                      placeholder="••••••••"
                      value={form.confirm}
                      onChange={set('confirm')}
                      autoComplete="new-password"
                    />
                  </div>
                </label>

                <label className="login__toggle fade-in">
                  <input
                    type="checkbox"
                    checked={asAdmin}
                    onChange={(e) => setAsAdmin(e.target.checked)}
                  />
                  <span>Register as Admin</span>
                </label>

                {asAdmin && (
                  <label className="field fade-in">
                    <span>Admin Code</span>
                    <input
                      className="input"
                      type="text"
                      placeholder="Enter admin code"
                      value={form.adminCode}
                      onChange={set('adminCode')}
                    />
                  </label>
                )}
              </>
            )}

            {error && <p className="form-error" role="alert">{error}</p>}
            {done && (
              <p className="form-ok" role="status">
                <Icon name="check" size={16} /> {mode === 'login' ? 'Signed in' : 'Account created'} — redirecting…
              </p>
            )}

            <button type="submit" className="btn btn--solid btn--block" disabled={submitting || done}>
              {submitting ? 'Please wait…' : mode === 'login' ? 'Log In' : 'Create account'} <Icon name="arrow" size={18} />
            </button>
          </form>
        </section>
      </div>
    </div>
  )
}
