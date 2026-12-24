import { useEffect } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import Navbar from './Navbar.jsx'

export default function Layout() {
  const { pathname } = useLocation()

  // Always start a new page at the top.
  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'instant' })
  }, [pathname])

  return (
    <>
      <Navbar />
      <main key={pathname} className="page">
        <Outlet />
      </main>
    </>
  )
}
