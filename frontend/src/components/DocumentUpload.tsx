import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import type { ChangeEvent } from 'react'
import { checkFile, requiredDocuments } from '../documents'
import '../css/DocumentUpload.css'

export type SelectedFiles = Record<string, File | undefined>

type Props = {
  category: string
  files: SelectedFiles
  onChange: (files: SelectedFiles) => void
  disabled?: boolean
}

function formatSize(bytes: number): string {
  if (bytes < 1024 * 1024) return `${Math.ceil(bytes / 1024)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

function DocumentUpload({ category, files, onChange, disabled = false }: Props) {
  const [errors, setErrors] = useState<Record<string, string>>({})
  const inputRefs = useRef<Record<string, HTMLInputElement | null>>({})

  const docs = useMemo(() => requiredDocuments(category), [category])

  useEffect(() => {
    const allowed = new Set(docs.map((doc) => doc.type))
    setErrors((prev) => {
      let changed = false
      const next: Record<string, string> = {}
      for (const [docType, msg] of Object.entries(prev)) {
        if (allowed.has(docType) && msg) {
          next[docType] = msg
        } else if (msg) {
          changed = true
        }
      }
      return changed ? next : prev
    })
  }, [docs])

  const uploadedCount = useMemo(
    () => docs.reduce((count, { type }) => count + (files[type] ? 1 : 0), 0),
    [docs, files],
  )

  const handleFile = useCallback(
    (type: string, event: ChangeEvent<HTMLInputElement>) => {
      const file = event.target.files?.[0]
      if (!file) return

      const error = checkFile(file)
      setErrors((prev) => {
        const next = { ...prev }
        if (error) next[type] = error
        else delete next[type]
        return next
      })

      const nextFiles: SelectedFiles = { ...files }
      if (error) {
        delete nextFiles[type]
        event.target.value = ''
      } else {
        nextFiles[type] = file
      }
      onChange(nextFiles)
    },
    [files, onChange],
  )

  const handleRemove = useCallback(
    (type: string) => {
      setErrors((prev) => {
        if (!(type in prev)) return prev
        const next = { ...prev }
        delete next[type]
        return next
      })

      const nextFiles: SelectedFiles = { ...files }
      delete nextFiles[type]
      onChange(nextFiles)

      const input = inputRefs.current[type]
      if (input) input.value = ''
    },
    [files, onChange],
  )

  const isComplete = docs.length > 0 && uploadedCount === docs.length

  return (
    <section className="du-section" aria-labelledby="du-heading">
      <header className="du-header">
        <div>
          <h2 id="du-heading">Required Documents</h2>
          <p>PDF, JPG, or PNG • Maximum 2 MB per file</p>
        </div>
        <span className={`du-counter ${isComplete ? 'is-complete' : ''}`}>
          {uploadedCount} / {docs.length} selected
        </span>
      </header>

      {docs.length === 0 ? (
        <p className="du-empty">Select an applicant category to view required documents.</p>
      ) : (
        <div className="du-list">
          {docs.map(({ type, label }) => {
            const file = files[type]
            const error = errors[type]
            const errorId = `du-error-${type}`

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
                    <p id={errorId} className="du-error" role="alert">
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
                    disabled={disabled}
                    aria-invalid={Boolean(error)}
                    aria-describedby={error ? errorId : undefined}
                    onChange={(event) => handleFile(type, event)}
                  />
                  <label
                    htmlFor={type}
                    className={`du-btn-choose ${disabled ? 'is-disabled' : ''}`}
                    aria-disabled={disabled}
                  >
                    {file ? 'Replace' : 'Choose file'}
                  </label>
                  {file && (
                    <button
                      type="button"
                      className="du-btn-remove"
                      disabled={disabled}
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
      )}
    </section>
  )
}

export default DocumentUpload