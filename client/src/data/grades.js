// Grade → grade-point mapping used by the SGPA calculator.
// ⚠️ Verify against the BMSCE grading scheme and edit if needed.
export const GRADES = [
  { g: 'O', p: 10 },
  { g: 'A+', p: 9 },
  { g: 'A', p: 8 },
  { g: 'B+', p: 7 },
  { g: 'B', p: 6 },
  { g: 'C', p: 5 },
  { g: 'P', p: 4 },
  { g: 'F', p: 0 },
]

export const GP = Object.fromEntries(GRADES.map((x) => [x.g, x.p]))
