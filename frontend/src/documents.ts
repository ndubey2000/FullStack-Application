const MAX_SIZE_BYTES = 2 * 1024 * 1024
const ALLOWED_TYPES = ['application/pdf', 'image/jpeg', 'image/png']

export type RequiredDocument = { type: string; label: string }

export function requiredDocuments(category: string): RequiredDocument[] {
  const documents = [
    { type: 'MARKSHEETS', label: 'Marksheets' },
    { type: 'CET_SCORE_CARD', label: 'CET score card' },
    { type: 'DOMICILE_CERTIFICATE', label: 'Domicile certificate' },
  ]

  if (category === 'EWS') {
    documents.push({ type: 'EWS_CERTIFICATE', label: 'EWS certificate' })
  } else if (category !== '' && category !== 'OPEN') {
    documents.push(
      { type: 'CASTE_CERTIFICATE', label: 'Caste certificate' },
      { type: 'CASTE_VALIDITY', label: 'Caste validity certificate' },
    )
  }

  return documents
}

export function checkFile(file: File): string {
  if (!ALLOWED_TYPES.includes(file.type)) {
    return 'Choose a PDF, JPG or PNG file'
  }
  if (file.size > MAX_SIZE_BYTES) {
    return 'This file is over 2 MB. Choose a smaller one'
  }
  return ''
}