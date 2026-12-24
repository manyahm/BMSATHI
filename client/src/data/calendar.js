// ⚠️ SAMPLE DATA — replace with the official academic calendar.
// type: 'holiday' | 'cie' | 'see' | 'event'
// `end` is optional (for ranges). Dates are YYYY-MM-DD.
export const CALENDAR_YEAR = 2026

export const events = [
  { date: '2026-01-26', title: 'Republic Day', type: 'holiday' },
  { date: '2026-03-19', title: 'Ugadi', type: 'holiday' },
  { date: '2026-04-06', end: '2026-04-10', title: 'CIE 1', type: 'cie' },
  { date: '2026-05-04', end: '2026-05-08', title: 'CIE 2', type: 'cie' },
  { date: '2026-06-15', end: '2026-06-27', title: 'Semester End Exams (SEE)', type: 'see' },
  { date: '2026-08-15', title: 'Independence Day', type: 'holiday' },
  { date: '2026-09-14', end: '2026-09-18', title: 'CIE 1', type: 'cie' },
  { date: '2026-10-02', title: 'Gandhi Jayanti', type: 'holiday' },
  { date: '2026-11-01', title: 'Kannada Rajyotsava', type: 'holiday' },
  { date: '2026-11-05', title: 'Diwali', type: 'holiday' },
  { date: '2026-11-18', end: '2026-11-20', title: 'CIE 2', type: 'cie' },
  { date: '2026-12-14', end: '2026-12-26', title: 'Semester End Exams (SEE)', type: 'see' },
  { date: '2026-12-25', title: 'Christmas', type: 'holiday' },
]
