export default function PageHead({ eyebrow, title, sub, children }) {
  return (
    <header className="pagehead">
      {eyebrow && <p className="eyebrow">{eyebrow}</p>}
      <h1 className="pagehead__title">{title}</h1>
      <span className="pagehead__rule" aria-hidden="true" />
      {sub && <p className="pagehead__sub">{sub}</p>}
      {children}
    </header>
  )
}
