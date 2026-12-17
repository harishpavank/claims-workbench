interface Props {
  page: number; // zero-based
  size: number;
  totalElements: number;
  totalPages: number;
  onPage: (page: number) => void;
}

export function Pagination({ page, size, totalElements, totalPages, onPage }: Props) {
  const first = totalElements === 0 ? 0 : page * size + 1;
  const last = Math.min((page + 1) * size, totalElements);
  return (
    <nav className="pagination" aria-label="Pages">
      <p className="pagination-range" role="status">
        Showing {first}–{last} of {totalElements}
      </p>
      {totalPages > 1 && (
        <div className="pagination-buttons">
          <button type="button" className="button" disabled={page === 0} onClick={() => onPage(page - 1)}>
            Previous
          </button>
          <span className="pagination-page">Page {page + 1} of {totalPages}</span>
          <button type="button" className="button" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>
            Next
          </button>
        </div>
      )}
    </nav>
  );
}
