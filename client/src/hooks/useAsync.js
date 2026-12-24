import { useEffect, useState } from 'react'

// Runs an async loader once and returns { data, error, loading }.
// Uses synchronous cache peek when available so revisited pages render with zero flicker.
export default function useAsync(load) {
  const [state, setState] = useState(() => {
    const cached = typeof load?.peek === 'function' ? load.peek() : null
    return cached ? { data: cached, error: null, loading: false } : { data: null, error: null, loading: true }
  })

  useEffect(() => {
    const cached = typeof load?.peek === 'function' ? load.peek() : null
    if (cached) return
    let alive = true
    load()
      .then((data) => alive && setState({ data, error: null, loading: false }))
      .catch((error) =>
        alive &&
        setState({
          data: null,
          error: error?.message || String(error),
          loading: false,
        }),
      )
    return () => {
      alive = false
    }
  }, [load])

  return state
}
