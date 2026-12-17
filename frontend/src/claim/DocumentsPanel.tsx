import { useId, useRef, useState, type FormEvent } from 'react';
import { documentContentUrl, useClaimDocuments, useUploadDocument } from '../api/claimDetail';
import { errorMessage } from '../api/client';
import { MAX_UPLOAD_BYTES } from '../api/types';
import { ErrorState } from '../components/QueryStates';
import { formatBytes, formatDateTime } from '../format';

const TYPE_LABELS: Record<string, string> = {
  'application/pdf': 'PDF',
  'image/jpeg': 'JPG',
  'image/png': 'PNG',
};

export function DocumentsPanel({ claimId }: { claimId: number }) {
  const id = useId();
  const documents = useClaimDocuments(claimId);
  const upload = useUploadDocument(claimId);
  const fileInput = useRef<HTMLInputElement>(null);
  const [localError, setLocalError] = useState('');
  const [uploaded, setUploaded] = useState('');

  function submit(event: FormEvent) {
    event.preventDefault();
    setLocalError('');
    setUploaded('');
    upload.reset();
    const file = fileInput.current?.files?.[0];
    if (!file) {
      setLocalError('Choose a file to upload.');
      return;
    }
    if (file.size > MAX_UPLOAD_BYTES) {
      setLocalError(`${file.name} is larger than the 10 MB limit.`);
      return;
    }
    upload.mutate(file, {
      onSuccess: (document) => {
        setUploaded(`Uploaded ${document.fileName}.`);
        if (fileInput.current) fileInput.current.value = '';
      },
    });
  }

  const error = localError || (upload.isError ? errorMessage(upload.error) : '');

  return (
    <section id="documents" className="panel" aria-labelledby={`${id}-heading`} tabIndex={-1}>
      <h2 id={`${id}-heading`}>Documents</h2>

      {documents.isPending ? (
        <p className="muted" role="status">Loading documents…</p>
      ) : documents.isError ? (
        <ErrorState what="documents" error={documents.error} onRetry={() => documents.refetch()}
                    retrying={documents.isFetching} />
      ) : documents.data.length === 0 ? (
        <p className="muted">No documents yet.</p>
      ) : (
        <table className="list-table">
          <caption className="visually-hidden">Documents, newest first</caption>
          <thead>
            <tr>
              <th scope="col">File</th>
              <th scope="col">Type</th>
              <th scope="col" className="num">Size</th>
              <th scope="col">Uploaded</th>
            </tr>
          </thead>
          <tbody>
            {documents.data.map((document) => (
              <tr key={document.id}>
                <th scope="row">
                  <a href={documentContentUrl(document.id)} download={document.fileName}>{document.fileName}</a>
                </th>
                <td>{TYPE_LABELS[document.contentType] ?? document.contentType}</td>
                <td className="num">{formatBytes(document.sizeBytes)}</td>
                <td>
                  <time dateTime={document.uploadedAt}>{formatDateTime(document.uploadedAt)}</time>
                  <span className="muted"> by {document.uploadedBy}</span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <form className="upload-form" onSubmit={submit}>
        <label htmlFor={`${id}-file`}>Add a document</label>
        <div className="upload-row">
          <input ref={fileInput} id={`${id}-file`} type="file" aria-describedby={`${id}-file-hint`}
                 accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                 onChange={() => { setLocalError(''); setUploaded(''); upload.reset(); }} />
          <button type="submit" className="button" disabled={upload.isPending}>
            {upload.isPending ? 'Uploading…' : 'Upload'}
          </button>
        </div>
        <p id={`${id}-file-hint`} className="hint">PDF, JPG or PNG, up to 10 MB.</p>
      </form>
      {error && <p className="form-error" role="alert">{error}</p>}
      <p className="announcement" role="status">{uploaded}</p>
    </section>
  );
}
