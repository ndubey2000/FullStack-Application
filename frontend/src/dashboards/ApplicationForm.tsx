import { useEffect, useMemo, useState } from 'react'
import type { ChangeEvent, FormEvent } from 'react'
import { submitApplication, uploadDocument } from '../api/applications'
import type { Application } from '../api/applications'
import { requiredDocuments } from '../documents'
import DocumentUpload from '../components/DocumentUpload'
import type { SelectedFiles } from '../components/DocumentUpload'
import '../css/ApplicationForm.css'

const emptyForm = {
  name: '',
  dob: '',
  mobile: '',
  email: '',
  cetRollNo: '',
  category: '',
}

const CATEGORIES = [
  { value: 'OPEN', label: 'OPEN' },
  { value: 'SC', label: 'SC' },
  { value: 'ST', label: 'ST' },
  { value: 'OBC', label: 'OBC' },
  { value: 'VJ_NT', label: 'VJ / NT' },
  { value: 'SEBC', label: 'SEBC' },
  { value: 'EWS', label: 'EWS' },
]

type FormValues = typeof emptyForm
type FormErrors = Partial<FormValues>

function getLocalTodayIso(): string {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function validate(values: FormValues): FormErrors {
  const errors: FormErrors = {}

  if (!values.name.trim()) {
    errors.name = 'Enter your full name'
  }
  if (!values.dob) {
    errors.dob = 'Enter your date of birth'
  } else if (values.dob >= getLocalTodayIso()) {
    errors.dob = 'Date of birth must be in the past'
  }
  if (!/^[6-9]\d{9}$/.test(values.mobile.trim())) {
    errors.mobile = 'Enter a 10-digit mobile number, without +91'
  }
  if (!/^\S+@\S+\.\S+$/.test(values.email.trim())) {
    errors.email = 'Enter a valid email address'
  }
  if (!values.cetRollNo.trim()) {
    errors.cetRollNo = 'Enter your CET roll number'
  }
  if (!values.category) {
    errors.category = 'Select your category'
  }

  return errors
}

type Props = {
  loginEmail: string
  onSubmitted: (application: Application) => void
}

function ApplicationForm({ loginEmail, onSubmitted }: Props) {
  const [values, setValues] = useState<FormValues>({ ...emptyForm, email: loginEmail })
  const [errors, setErrors] = useState<FormErrors>({})
  const [files, setFiles] = useState<SelectedFiles>({})
  const [submitError, setSubmitError] = useState('')
  const [uploadProgress, setUploadProgress] = useState('')
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    setValues((prev) => (prev.email === loginEmail ? prev : { ...prev, email: loginEmail }))
  }, [loginEmail])

  const requiredDocs = useMemo(
    () => requiredDocuments(values.category),
    [values.category],
  )

  function handleChange(event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) {
    const { name, value } = event.target

    setValues((prev) => ({
      ...prev,
      [name]: name === 'cetRollNo' ? value.toUpperCase() : value,
    }))
    setErrors((prev) => ({ ...prev, [name]: undefined }))

    if (name === 'category') {
      const allowed = new Set(requiredDocuments(value).map((doc) => doc.type))
      setFiles((prev) => {
        const next: SelectedFiles = {}
        for (const [docType, file] of Object.entries(prev)) {
          if (file && allowed.has(docType)) next[docType] = file
        }
        return next
      })
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (isSaving) return

    setSubmitError('')
    setUploadProgress('')

    const cleanValues: FormValues = {
      ...values,
      name: values.name.trim(),
      mobile: values.mobile.trim(),
      email: values.email.trim().toLowerCase(),
      cetRollNo: values.cetRollNo.trim().toUpperCase(),
    }

    const foundErrors = validate(cleanValues)
    setErrors(foundErrors)
    if (Object.keys(foundErrors).length > 0) {
      setSubmitError('Please fix the fields marked in red.')
      return
    }

    const chosen = requiredDocuments(cleanValues.category).filter(({ type }) => files[type])
    if (chosen.length === 0) {
      setSubmitError('Attach at least one document before submitting.')
      return
    }

    setIsSaving(true)
    try {
      setUploadProgress('Submitting application details…')
      const application = await submitApplication(cleanValues)

      const failedLabels: string[] = []
      for (let i = 0; i < chosen.length; i += 1) {
        const { type, label } = chosen[i]
        setUploadProgress(`Uploading ${label} (${i + 1} of ${chosen.length})…`)
        try {
          await uploadDocument(application.applicationId, type, files[type]!)
        } catch {
          failedLabels.push(label)
        }
      }

      if (failedLabels.length > 0) {
        setUploadProgress(
          `Application submitted, but failed to upload: ${failedLabels.join(', ')}. You can retry them on the status screen.`,
        )
      }

      onSubmitted(application)
    } catch (problem) {
      setSubmitError(problem instanceof Error ? problem.message : 'Submission failed.')
      setUploadProgress('')
      setIsSaving(false)
    }
  }

  return (
    <main className="af-page">
      <header className="af-header">
        <span className="af-eyebrow">Admissions Portal</span>
        <h1>Admission Application</h1>
        <p>Complete your personal details and attach required documents to register.</p>
      </header>

      <form className="af-form" onSubmit={handleSubmit} noValidate>
        <section className="af-card" aria-labelledby="af-personal-heading">
          <div className="af-card-head">
            <h2 id="af-personal-heading">Personal Details</h2>
            <p>Use details matching your CET scorecard and official records.</p>
          </div>

          <div className="af-grid">
            <div className="af-field af-span-2">
              <label htmlFor="name">Full name</label>
              <input
                id="name"
                name="name"
                value={values.name}
                disabled={isSaving}
                placeholder="Enter full name as on ID"
                onChange={handleChange}
              />
              {errors.name && <p className="af-error" role="alert">{errors.name}</p>}
            </div>

            <div className="af-field">
              <label htmlFor="dob">Date of birth</label>
              <input
                id="dob"
                name="dob"
                type="date"
                max={getLocalTodayIso()}
                value={values.dob}
                disabled={isSaving}
                onChange={handleChange}
              />
              {errors.dob && <p className="af-error" role="alert">{errors.dob}</p>}
            </div>

            <div className="af-field">
              <label htmlFor="mobile">Mobile number</label>
              <input
                id="mobile"
                name="mobile"
                type="tel"
                inputMode="numeric"
                maxLength={10}
                placeholder="10-digit number (no +91)"
                value={values.mobile}
                disabled={isSaving}
                onChange={handleChange}
              />
              {errors.mobile && <p className="af-error" role="alert">{errors.mobile}</p>}
            </div>

            <div className="af-field">
              <label htmlFor="email">Email address</label>
              <input
                id="email"
                name="email"
                type="email"
                value={values.email}
                readOnly
                aria-readonly="true"
              />
              {errors.email && <p className="af-error" role="alert">{errors.email}</p>}
            </div>

            <div className="af-field">
              <label htmlFor="cetRollNo">CET roll number</label>
              <input
                id="cetRollNo"
                name="cetRollNo"
                className="af-mono"
                placeholder="e.g. CET202600123"
                value={values.cetRollNo}
                disabled={isSaving}
                onChange={handleChange}
              />
              {errors.cetRollNo && <p className="af-error" role="alert">{errors.cetRollNo}</p>}
            </div>

            <div className="af-field af-span-2">
              <label htmlFor="category">Category</label>
              <select
                id="category"
                name="category"
                value={values.category}
                disabled={isSaving}
                onChange={handleChange}
              >
                <option value="">Choose one</option>
                {CATEGORIES.map(({ value, label }) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
              {errors.category && <p className="af-error" role="alert">{errors.category}</p>}
            </div>
          </div>
        </section>

        <DocumentUpload category={values.category} files={files} onChange={setFiles} />

        {uploadProgress && (
          <div className="af-progress" role="status" aria-live="polite">
            {uploadProgress}
          </div>
        )}

        {submitError && (
          <div className="af-alert" role="alert">
            {submitError}
          </div>
        )}

        <div className="af-footer">
          <span className="af-hint">
            {requiredDocs.length > 0
              ? `${requiredDocs.length} document slots configured for ${values.category}.`
              : 'Select a category above to see its required document checklist.'}
          </span>
          <button type="submit" className="af-submit" disabled={isSaving}>
            {isSaving ? 'Submitting…' : 'Submit application'}
          </button>
        </div>
      </form>
    </main>
  )
}

export default ApplicationForm