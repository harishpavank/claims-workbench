import { Link, Route, Routes } from 'react-router';
import { CaseloadPage } from './caseload/CaseloadPage';
import { ClaimPlaceholderPage } from './claim/ClaimPlaceholderPage';

export function App() {
  return (
    <>
      <a href="#main" className="skip-link">Skip to content</a>
      <header className="app-header">
        <Link to="/" className="brand">Claims Workbench</Link>
      </header>
      <main id="main" tabIndex={-1}>
        <Routes>
          <Route path="/" element={<CaseloadPage />} />
          <Route path="/claims/:id" element={<ClaimPlaceholderPage />} />
          <Route path="*" element={<NotFound />} />
        </Routes>
      </main>
    </>
  );
}

function NotFound() {
  return (
    <>
      <title>Not found · Claims Workbench</title>
      <h1>Page not found</h1>
      <p><Link to="/">Go to the caseload</Link></p>
    </>
  );
}
