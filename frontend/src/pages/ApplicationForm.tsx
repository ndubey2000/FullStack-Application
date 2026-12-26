import { useState } from 'react'
import type { ChangeEvent, FormEvent } from 'react'
import { submitApplication, uploadDocument } from '../api/applications'
import type { Application } from '../api/applications'
import { requiredDocuments } from '../documents'
import DocumentUpload from './DocumentUpload'
import type { SelectedFiles } from './DocumentUpload'
import './ApplicationForm.css'

const emptyForm = {
  name: '',
  dob: '',
  mobile: '',
  email: '',
  cetRollNo: '',
  category: '',
}

type FormValues = typeof emptyForm
type FormErrors = Partial<FormValues>

function validate(values: FormValues): FormErrors {
  const errors: FormErrors = {}

  if (!values.name.trim()) {
    errors.name = 'Enter your full name'
  }
  if (!values.dob) {
    errors.dob = 'Enter your date of birth'
  } else if (new Date(values.dob) >= new Date()) {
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
  const [isSaving, setIsSaving] = useState(false)

  function handleChange(event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) {
    const { name, value } = event.target
    setValues({ ...values, [name]: value })
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmitError('')

    const foundErrors = validate(values)
    setErrors(foundErrors)
    if (Object.keys(foundErrors).length > 0) {
      setSubmitError('Please fix the fields marked in red')
      return
    }

    const chosen = requiredDocuments(values.category).filter(({ type }) => files[type])
    if (chosen.length === 0) {
      setSubmitError('Attach at least one document')
      return
    }

    setIsSaving(true)
    try {
      const application = await submitApplication({ ...values, mobile: values.mobile.trim() })
      for (const { type } of chosen) {
        // If one upload fails, the next page shows it as not uploaded so it can be tried again
        await uploadDocument(application.applicationId, type, files[type]!).catch(() => undefined)
      }
      onSubmitted(application)
    } catch (problem) {
      setSubmitError((problem as Error).message)
      setIsSaving(false)
    }
  }

  return (
    <main className="application-page">
      <h1>Admission application</h1>
      <h2>Personal details</h2>

      <form onSubmit={handleSubmit} noValidate>
        <label htmlFor="name">Full name</label>
        <input id="name" name="name" value={values.name} onChange={handleChange} />
        {errors.name && <p className="field-error">{errors.name}</p>}

        <label htmlFor="dob">Date of birth</label>
        <input id="dob" name="dob" type="date" value={values.dob} onChange={handleChange} />
        {errors.dob && <p className="field-error">{errors.dob}</p>}

        <label htmlFor="mobile">Mobile number</label>
        <input id="mobile" name="mobile" type="tel" value={values.mobile} onChange={handleChange} />
        {errors.mobile && <p className="field-error">{errors.mobile}</p>}

        <label htmlFor="email">Email</label>
        <input id="email" name="email" type="email" value={values.email} readOnly />
        {errors.email && <p className="field-error">{errors.email}</p>}

        <label htmlFor="cetRollNo">CET roll number</label>
        <input id="cetRollNo" name="cetRollNo" value={values.cetRollNo} onChange={handleChange} />
        {errors.cetRollNo && <p className="field-error">{errors.cetRollNo}</p>}

        <label htmlFor="category">Category</label>
        <select id="category" name="category" value={values.category} onChange={handleChange}>
          <option value="">Choose one</option>
          <option value="OPEN">OPEN</option>
          <option value="SC">SC</option>
          <option value="ST">ST</option>
          <option value="OBC">OBC</option>
          <option value="VJ_NT">VJ / NT</option>
          <option value="SEBC">SEBC</option>
          <option value="EWS">EWS</option>
        </select>
        {errors.category && <p className="field-error">{errors.category}</p>}

        <DocumentUpload category={values.category} files={files} onChange={setFiles} />

        <button type="submit" disabled={isSaving}>
          {isSaving ? 'Submitting…' : 'Submit application'}
        </button>
        {submitError && <p className="field-error">{submitError}</p>}
      </form>
    </main>
  )
}

export default ApplicationForm