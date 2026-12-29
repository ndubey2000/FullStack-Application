import { useRef, useState } from 'react'
import type { ChangeEvent } from 'react'
import { checkFile, requiredDocuments } from '../documents'
import '../css/DocumentUpload.css'

export type SelectedFiles = Record<string, File | undefined>

type Props = {
  category: string
  files: SelectedFiles
  onChange: (files: SelectedFiles) => void
}

function formatSize(bytes: number): string {
  if (bytes < 1024 * 1024) return `${Math.ceil(bytes / 1024)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

function DocumentUpload({ category, files, onChange }: Props) {
  const [errors, setErrors] = useState<Record<string, string>>({})
  const inputRefs = useRef<Record<string, HTMLInputElement | null>>({})

  const docs = requiredDocuments(category)
  const uploadedCount = docs.filter(({ type }) => Boolean(files[type])).length

  function handleFile(type: string, event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return

    const error = checkFile(file)
    setErrors((prev) => ({ ...prev, [type]: error }))
    onChange({ ...files, [type]: error ? undefined : file })

    if (error) {
      event.target.value = ''
    }
  }

  function handleRemove(type: string) {
    setErrors((prev) => ({ ...prev, [type]: '' }))
    onChange({ ...files, [type]: undefined })
    const input = inputRefs.current[type]
    if (input) input.value = ''
  }

  return (
    <section className="du-section" aria-labelledby="du-heading">
      <header className="du-header">
        <div>
          <h2 id="du-heading">Required Documents</h2>
          <p>PDF, JPG, or PNG • Maximum 2 MB per file</p>
        </div>
        <span
          className={`du-counter ${uploadedCount === docs.length && docs.length > 0 ? 'is-complete' : ''}`}
        >
          {uploadedCount} / {docs.length} selected
        </span>
      </header>

      <div className="du-list">
        {docs.map(({ type, label }) => {
          const file = files[type]
          const error = errors[type]

          return (
            <div
              key={type}
              className={`du-item ${file ? 'is-selected' : ''} ${error ? 'has-error' : ''}`}
            >
              <div className="du-item-main">
                <label className="du-label" htmlFor={type}>
                  {label}
                </label>

                {file ? (
                  <div className="du-file-meta">
                    <span className="du-file-name" title={file.name}>
                      {file.name}
                    </span>
                    <span className="du-file-size">{formatSize(file.size)}</span>
                  </div>
                ) : (
                  <span className="du-hint">No file chosen</span>
                )}

                {error && (
                  <p className="du-error" role="alert">
                    {error}
                  </p>
                )}
              </div>

              <div className="du-actions">
                <input
                  ref={(el) => {
                    inputRefs.current[type] = el
                  }}
                  id={type}
                  className="du-file-input"
                  type="file"
                  accept=".pdf,.jpg,.jpeg,.png"
                  onChange={(event) => handleFile(type, event)}
                />
                <label htmlFor={type} className="du-btn-choose">
                  {file ? 'Replace' : 'Choose file'}
                </label>
                {file && (
                  <button
                    type="button"
                    className="du-btn-remove"
                    onClick={() => handleRemove(type)}
                  >
                    Remove
                  </button>
                )}
              </div>
            </div>
          )
        })}
      </div>
    </section>
  )
}

export default DocumentUpload