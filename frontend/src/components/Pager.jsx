// Previous / next controls for paginated lists. `data` is a PageResponse from the API.
export default function Pager({ data, onPage, disabled }) {
  if (!data || data.totalPages <= 1) return null
  return (
    <div className="toolbar" style={{ justifyContent: 'flex-end', marginTop: 12 }} aria-label="Pagination">
      <span className="muted small">
        Page {data.page + 1} of {data.totalPages} · {data.totalElements} total
      </span>
      <button type="button" className="btn btn-sm btn-ghost" disabled={disabled || data.page === 0}
        onClick={() => onPage(data.page - 1)}>Previous</button>
      <button type="button" className="btn btn-sm btn-ghost" disabled={disabled || data.page + 1 >= data.totalPages}
        onClick={() => onPage(data.page + 1)}>Next</button>
    </div>
  )
}
