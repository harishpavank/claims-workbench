import { Link, useLocation, useParams } from 'react-router';

/** Placeholder until the claim detail screen is built. */
export function ClaimPlaceholderPage() {
  const { id } = useParams();
  const location = useLocation();
  const caseloadSearch = (location.state as { caseloadSearch?: string } | null)?.caseloadSearch;
  const back = caseloadSearch ? `/?${caseloadSearch}` : '/';

  return (
    <>
      <title>{`Claim ${id} · Claims Workbench`}</title>
      <p><Link to={back}>← Back to caseload</Link></p>
      <h1>Claim {id}</h1>
      <p className="muted">The claim detail screen is not built yet.</p>
    </>
  );
}
