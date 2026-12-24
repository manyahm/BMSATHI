// A card with a soft light that follows the cursor.
// Usage: <Spot as={Link} to="/faculty" className="card">…</Spot>
export default function Spot({ as: Tag = 'div', className = '', children, ...rest }) {
  const onMove = (e) => {
    const r = e.currentTarget.getBoundingClientRect()
    e.currentTarget.style.setProperty('--mx', `${e.clientX - r.left}px`)
    e.currentTarget.style.setProperty('--my', `${e.clientY - r.top}px`)
  }
  return (
    <Tag className={`spot ${className}`} onMouseMove={onMove} {...rest}>
      {children}
    </Tag>
  )
}
