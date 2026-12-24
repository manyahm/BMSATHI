import { useEffect } from 'react'
import { Routes, Route, Navigate, useLocation } from 'react-router-dom'
import { useAuth } from './context/AuthContext.jsx'
import Layout from './components/Layout.jsx'
import Home from './pages/Home.jsx'
import Login from './pages/Login.jsx'
import Profile from './pages/Profile.jsx'
import Academics from './pages/Academics.jsx'
import Faculty from './pages/Faculty.jsx'
import CampusMap from './pages/CampusMap.jsx'
import Scholarships from './pages/Scholarships.jsx'
import Clubs from './pages/Clubs.jsx'
import Chatbot from './pages/Chatbot.jsx'
import Admin from './pages/Admin.jsx'
import NotFound from './pages/NotFound.jsx'

function RequireAuth({ children }) {
  const { user, loading } = useAuth()
  const location = useLocation()

  if (loading) {
    return (
      <div className="container section" style={{ paddingTop: 120 }}>
        <p className="count">Checking your BMSCE session…</p>
      </div>
    )
  }

  if (!user) {
    return <Navigate to="/login" replace state={{ from: location }} />
  }

  return children
}

export default function App() {
  const { pathname } = useLocation()
  useEffect(() => {
    window.scrollTo(0, 0)
  }, [pathname])

  return (
    <Routes>
      <Route path="/login" element={<Login />} />

      <Route element={<Layout />}>
        <Route index element={<Home />} />
        <Route path="academics" element={<Academics />} />
        <Route path="academics/:section" element={<Academics />} />
        <Route path="faculty" element={<Faculty />} />
        <Route path="map" element={<CampusMap />} />
        <Route path="scholarships" element={<Scholarships />} />
        <Route path="clubs" element={<Clubs />} />
        <Route path="profile" element={<RequireAuth><Profile /></RequireAuth>} />
        <Route path="sathi" element={<RequireAuth><Chatbot /></RequireAuth>} />
        <Route path="admin" element={<RequireAuth><Admin /></RequireAuth>} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}
