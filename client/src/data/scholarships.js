// ⚠️ SAMPLE DATA — verify names, dates, eligibility and links before publishing.
// type: 'government' | 'private'.  lastDate: YYYY-MM-DD  (card shows "Closing soon" if ≤ 30 days away)
export const scholarships = [
  {
    id: 's1', name: 'National Scholarship Portal · Post-Matric', type: 'government', lastDate: '2026-11-15',
    eligibility: 'Family income below ₹2.5 lakh per annum; minimum 50% in previous exam.',
    documents: ['Income certificate', 'Caste certificate', 'Aadhaar', 'Previous marksheet'],
    link: '#',
  },
  {
    id: 's2', name: 'Karnataka State Scholarship (SSP)', type: 'government', lastDate: '2026-12-20',
    eligibility: 'Karnataka domicile; eligible category and income as per SSP norms.',
    documents: ['Domicile certificate', 'Income certificate', 'Fee receipt', 'Bank passbook'],
    link: '#',
  },
  {
    id: 's3', name: 'AICTE Pragati (Girl Students)', type: 'government', lastDate: '2026-11-28',
    eligibility: 'Girl students in the first year of an AICTE-approved degree; family income up to ₹8 lakh.',
    documents: ['Admission letter', 'Income certificate', 'Aadhaar', 'Bank details'],
    link: '#',
  },
  {
    id: 's4', name: 'Reliance Foundation Undergraduate Scholarship', type: 'private', lastDate: '2027-01-31',
    eligibility: 'First-year UG students; merit and need based selection.',
    documents: ['Class 12 marksheet', 'Income proof', 'Statement of purpose', 'Passport photo'],
    link: '#',
  },
  {
    id: 's5', name: 'Tata Capital Pankh Scholarship', type: 'private', lastDate: '2027-03-15',
    eligibility: 'Students from underprivileged backgrounds with at least 60% in the last exam.',
    documents: ['Marksheet', 'Income certificate', 'Aadhaar', 'Admission proof'],
    link: '#',
  },
  {
    id: 's6', name: 'BMSCE Merit Scholarship', type: 'private', lastDate: '2026-10-20',
    eligibility: 'Top 5% of each department by CGPA, from the previous academic year.',
    documents: ['Latest grade card', 'Fee receipt'],
    link: '#',
  },
]
