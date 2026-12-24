import { Link } from 'react-router-dom'
import PageHead from '../components/PageHead.jsx'

export default function NotFound() {
  return (
    <div className="container page-section">
      <PageHead eyebrow="404" title="Lost in the dunes" sub="That page doesn’t exist. Let’s get you back on the path." />
      <Link to="/" className="btn btn--solid">Back to Home</Link>
    </div>
  )
}
