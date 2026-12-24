// PLACEHOLDER data for semesters 3-8. Same row shape as pCycle / cCycle:
//   [courseCode, courseName, credits]
// Replace with the real scheme (or load it from your database via services/data.js).
const CREDITS = [4, 4, 3, 3, 3, 2, 1]

const make = (sem) => ({
  sem,
  placeholder: true,
  rows: CREDITS.map((credits, i) => [`SEM${sem}-0${i + 1}`, `Course ${i + 1} (placeholder)`, credits]),
})

export const semesters = [3, 4, 5, 6, 7, 8].map(make)
