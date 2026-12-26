import { useState } from 'react'
import type { ChangeEvent } from 'react'
import { checkFile, requiredDocuments } from '../documents'

export type SelectedFiles = Record<string, File | undefined>

type Props = {
  category: string
  files: SelectedFiles
  onChange: (files: SelectedFiles) => void
}

function DocumentUpload({ category, files, onChange }: Props) {
  const [errors, setErrors] = useState<Record<string, string>>({})

  function handleFile(type: string, event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    if (!file) return

    const error = checkFile(file)
    setErrors({ ...errors, [type]: error })
    onChange({ ...files, [type]: error ? undefined : file })
    if (error) event.target.value = ''
  }

  return (
    <section className="document-section">
      <h2>Documents</h2>
      <p>PDF, JPG or PNG, up to 2 MB each.</p>

      {requiredDocuments(category).map(({ type, label }) => {
        const file = files[type]

        return (
          <div key={type}>
            <label htmlFor={type}>{label}</label>
            <input
              id={type}
              type="file"
              accept=".pdf,.jpg,.jpeg,.png"
              onChange={(event) => handleFile(type, event)}
            />
            {errors[type] && <p className="field-error">{errors[type]}</p>}
            {file && (
              <p className="document-selected">
                Selected: {file.name} ({Math.ceil(file.size / 1024)} KB)
              </p>
            )}
          </div>
        )
      })}
    </section>
  )
}

export default DocumentUpload