import { useCallback, useEffect, useMemo, useState } from 'react'
import type { ChangeEvent, FormEvent } from 'react'
import { submitApplication, uploadDocument } from '../api/applications'
import type { Application } from '../api/applications'
import { ApiError } from '../api/api'
import { requiredDocuments } from '../documents'
import DocumentUpload from './DocumentUpload'
import type { SelectedFiles } from './DocumentUpload'
import '../css/ApplicationForm.css'

const CATEGORIES = [
  { value: 'OPEN', label: 'OPEN' },
  { value: 'SC', label: 'SC' },
  { value: 'ST', label: 'ST' },
  { value: 'OBC', label: 'OBC' },
  { value: 'VJ_NT', label: 'VJ / NT' },
  { value: 'SEBC', label: 'SEBC' },
  { value: 'EWS', label: 'EWS' },
] as const

type FormValues = {
  name: string
  dob: string
  mobile: string
  email: string
  cetRollNo: string
  category: string
}

type FormErrors = Partial<Record<keyof FormValues, string>>

const EMPTY_FORM: FormValues = {
  name: '',
  dob: '',
  mobile: '',
  email: '',
  cetRollNo: '',
  category: '',
}

function getLocalTodayIso(): string {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function validate(values: FormValues, todayIso: string): FormErrors {
  const errors: FormErrors = {}

  if (!values.name.trim()) {
    errors.name = 'Enter your full name'
  }
  if (!values.dob) {
    errors.dob = 'Enter your date of birth'
  } else if (values.dob >= todayIso) {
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

function getErrorMessage(problem: unknown, fallback: string): string {
  if (problem instanceof ApiError) return problem.message
  if (problem instanceof Error) return problem.message
  return fallback
}

type Props = {
  loginEmail: string
  onSubmitted: (application: Application) => void
}

function ApplicationForm({ loginEmail, onSubmitted }: Props) {
  const todayIso = useMemo(() => getLocalTodayIso(), [])

  const [values, setValues] = useState<FormValues>({ ...EMPTY_FORM, email: loginEmail })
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

  const attachedCount = useMemo(
    () => requiredDocs.filter(({ type }) => Boolean(files[type])).length,
    [requiredDocs, files],
  )

  const handleChange = useCallback(
    (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
      const { name, value } = event.target
      const field = name as keyof FormValues

      const nextValue =
        field === 'cetRollNo'
          ? value.toUpperCase()
          : field === 'mobile'
            ? value.replace(/\D/g, '').slice(0, 10)
            : value

      setValues((prev) => ({ ...prev, [field]: nextValue }))
      setErrors((prev) => ({ ...prev, [field]: undefined }))

      if (field === 'category') {
        const allowed = new Set(requiredDocuments(value).map((doc) => doc.type))
        setFiles((prev) => {
          const next: SelectedFiles = {}
          for (const [docType, file] of Object.entries(prev)) {
            if (file && allowed.has(docType)) next[docType] = file
          }
          return next
        })
      }
    },
    [],
  )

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

    const foundErrors = validate(cleanValues, todayIso)
    setErrors(foundErrors)
    if (Object.keys(foundErrors).length > 0) {
      setSubmitError('Please fix the highlighted fields before submitting.')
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
      const succeededTypes: string[] = []

      for (let i = 0; i < chosen.length; i += 1) {
        const { type, label } = chosen[i]
        setUploadProgress(`Uploading ${label} (${i + 1} of ${chosen.length})…`)
        try {
          await uploadDocument(application.applicationId, type, files[type]!)
          succeededTypes.push(type)
        } catch {
          failedLabels.push(label)
        }
      }

      if (failedLabels.length > 0) {
        // Drop already-uploaded files so retrying only sends failed ones
        setFiles((prev) => {
          const remaining: SelectedFiles = {}
          for (const [docType, file] of Object.entries(prev)) {
            if (file && !succeededTypes.includes(docType)) remaining[docType] = file
          }
          return remaining
        })
        setSubmitError(
          `Application ${application.applicationNo} was created, but ${failedLabels.length} upload(s) failed: ${failedLabels.join(', ')}. Retry those uploads before continuing.`,
        )
        setUploadProgress('')
        setIsSaving(false)
        return
      }

      onSubmitted(application)
    } catch (problem) {
      setSubmitError(getErrorMessage(problem, 'Submission failed.'))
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
                type="text"
                value={values.name}
                disabled={isSaving}
                aria-invalid={Boolean(errors.name)}
                aria-describedby={errors.name ? 'name-error' : undefined}
                placeholder="Enter full name as on ID"
                onChange={handleChange}
              />
              {errors.name && (
                <p id="name-error" className="af-error" role="alert">
                  {errors.name}
                </p>
              )}
            </div>

            <div className="af-field">
              <label htmlFor="dob">Date of birth</label>
              <input
                id="dob"
                name="dob"
                type="date"
                max={todayIso}
                value={values.dob}
                disabled={isSaving}
                aria-invalid={Boolean(errors.dob)}
                aria-describedby={errors.dob ? 'dob-error' : undefined}
                onChange={handleChange}
              />
              {errors.dob && (
                <p id="dob-error" className="af-error" role="alert">
                  {errors.dob}
                </p>
              )}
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
                aria-invalid={Boolean(errors.mobile)}
                aria-describedby={errors.mobile ? 'mobile-error' : undefined}
                onChange={handleChange}
              />
              {errors.mobile && (
                <p id="mobile-error" className="af-error" role="alert">
                  {errors.mobile}
                </p>
              )}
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
                aria-invalid={Boolean(errors.email)}
                aria-describedby={errors.email ? 'email-error' : undefined}
              />
              {errors.email && (
                <p id="email-error" className="af-error" role="alert">
                  {errors.email}
                </p>
              )}
            </div>

            <div className="af-field">
              <label htmlFor="cetRollNo">CET roll number</label>
              <input
                id="cetRollNo"
                name="cetRollNo"
                type="text"
                className="af-mono"
                placeholder="e.g. CET202600123"
                value={values.cetRollNo}
                disabled={isSaving}
                aria-invalid={Boolean(errors.cetRollNo)}
                aria-describedby={errors.cetRollNo ? 'cet-error' : undefined}
                onChange={handleChange}
              />
              {errors.cetRollNo && (
                <p id="cet-error" className="af-error" role="alert">
                  {errors.cetRollNo}
                </p>
              )}
            </div>

            <div className="af-field af-span-2">
              <label htmlFor="category">Category</label>
              <select
                id="category"
                name="category"
                value={values.category}
                disabled={isSaving}
                aria-invalid={Boolean(errors.category)}
                aria-describedby={errors.category ? 'category-error' : undefined}
                onChange={handleChange}
              >
                <option value="">Choose one</option>
                {CATEGORIES.map(({ value, label }) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
              {errors.category && (
                <p id="category-error" className="af-error" role="alert">
                  {errors.category}
                </p>
              )}
            </div>
          </div>
        </section>

        <DocumentUpload
          category={values.category}
          files={files}
          onChange={setFiles}
          disabled={isSaving}
        />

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
              ? `${attachedCount} of ${requiredDocs.length} document slots attached for ${values.category}.`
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