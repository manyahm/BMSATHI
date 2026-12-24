// ⚠️ SAMPLE DATA — names, cabins and timetables are made up. Replace with real data.
export const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

// 6 teaching periods per day; a lunch break sits between period 4 and 5.
export const PERIODS = [
  '9:00–10:00',
  '10:00–11:00',
  '11:15–12:15',
  '12:15–1:15',
  '2:00–3:00',
  '3:00–4:00',
]

// Helper: sched([['Mon', 1, 'Data Structures', 'CSE 3A'], …])  (period numbers are 1–6)
function sched(entries) {
  const grid = Object.fromEntries(DAYS.map((d) => [d, Array(PERIODS.length).fill(null)]))
  entries.forEach(([day, period, subject, room]) => {
    grid[day][period - 1] = { subject, room }
  })
  return grid
}

export const faculty = [
  {
    id: 'f1', name: 'Dr. Ananya Rao', dept: 'CSE', designation: 'Professor & HoD',
    cabin: 'PG Block · 2nd Floor · 204', email: 'ananya.cse@bmsce.ac.in',
    schedule: sched([
      ['Mon', 1, 'Data Structures', 'CSE 3A'], ['Mon', 3, 'Data Structures Lab', 'Lab 2'], ['Mon', 4, 'Data Structures Lab', 'Lab 2'],
      ['Tue', 2, 'Algorithms', 'CSE 4B'], ['Wed', 1, 'Data Structures', 'CSE 3A'], ['Wed', 5, 'Algorithms', 'CSE 4B'],
      ['Thu', 3, 'Mentoring', 'Cabin'], ['Fri', 2, 'Algorithms', 'CSE 4B'], ['Fri', 5, 'Data Structures', 'CSE 3A'],
    ]),
  },
  {
    id: 'f2', name: 'Prof. Karthik Menon', dept: 'CSE', designation: 'Associate Professor',
    cabin: 'PG Block · 1st Floor · 112', email: 'karthik.cse@bmsce.ac.in',
    schedule: sched([
      ['Mon', 2, 'Operating Systems', 'CSE 5A'], ['Tue', 1, 'Operating Systems', 'CSE 5A'], ['Tue', 5, 'OS Lab', 'Lab 4'], ['Tue', 6, 'OS Lab', 'Lab 4'],
      ['Wed', 3, 'Computer Networks', 'CSE 5B'], ['Thu', 2, 'Computer Networks', 'CSE 5B'], ['Fri', 1, 'Operating Systems', 'CSE 5A'], ['Sat', 2, 'Computer Networks', 'CSE 5B'],
    ]),
  },
  {
    id: 'f3', name: 'Dr. Meera Iyer', dept: 'ISE', designation: 'Professor',
    cabin: 'PG Block · 2nd Floor · 210', email: 'meera.ise@bmsce.ac.in',
    schedule: sched([
      ['Mon', 3, 'Machine Learning', 'ISE 6A'], ['Tue', 3, 'Machine Learning', 'ISE 6A'], ['Wed', 2, 'AI Lab', 'Lab 6'], ['Wed', 3, 'AI Lab', 'Lab 6'],
      ['Thu', 1, 'Machine Learning', 'ISE 6A'], ['Fri', 4, 'Research Hours', 'Cabin'],
    ]),
  },
  {
    id: 'f4', name: 'Prof. Rohan Deshpande', dept: 'ISE', designation: 'Assistant Professor',
    cabin: 'PG Block · 1st Floor · 118', email: 'rohan.ise@bmsce.ac.in',
    schedule: sched([
      ['Mon', 1, 'Database Systems', 'ISE 4A'], ['Tue', 2, 'Database Systems', 'ISE 4A'], ['Wed', 4, 'DBMS Lab', 'Lab 3'], ['Wed', 5, 'DBMS Lab', 'Lab 3'],
      ['Thu', 3, 'Web Technologies', 'ISE 4B'], ['Fri', 2, 'Web Technologies', 'ISE 4B'], ['Sat', 1, 'Database Systems', 'ISE 4A'],
    ]),
  },
  {
    id: 'f5', name: 'Dr. Sneha Kulkarni', dept: 'ECE', designation: 'Professor',
    cabin: 'Main Block · 1st Floor · 105', email: 'sneha.ece@bmsce.ac.in',
    schedule: sched([
      ['Mon', 2, 'Digital Signal Processing', 'ECE 5A'], ['Tue', 1, 'Digital Signal Processing', 'ECE 5A'], ['Wed', 1, 'VLSI Design', 'ECE 6A'],
      ['Thu', 5, 'DSP Lab', 'Lab 9'], ['Thu', 6, 'DSP Lab', 'Lab 9'], ['Fri', 3, 'VLSI Design', 'ECE 6A'],
    ]),
  },
  {
    id: 'f6', name: 'Prof. Vikram Shetty', dept: 'ECE', designation: 'Associate Professor',
    cabin: 'Main Block · 1st Floor · 108', email: 'vikram.ece@bmsce.ac.in',
    schedule: sched([
      ['Mon', 4, 'Analog Circuits', 'ECE 3B'], ['Tue', 4, 'Analog Circuits', 'ECE 3B'], ['Wed', 2, 'Basic Electronics', 'Common 1C'],
      ['Fri', 1, 'Analog Circuits', 'ECE 3B'], ['Fri', 5, 'Electronics Lab', 'Lab 8'], ['Fri', 6, 'Electronics Lab', 'Lab 8'],
    ]),
  },
  {
    id: 'f7', name: 'Dr. Lakshmi Narayan', dept: 'Mathematics', designation: 'Professor',
    cabin: 'Main Block · Ground Floor · G12', email: 'lakshmi.math@bmsce.ac.in',
    schedule: sched([
      ['Mon', 1, 'Calculus & Linear Algebra', 'Common 1A'], ['Tue', 1, 'Calculus & Linear Algebra', 'Common 1A'], ['Wed', 1, 'Calculus & Linear Algebra', 'Common 1A'],
      ['Thu', 2, 'Tutorial', 'Common 1A'], ['Fri', 3, 'Differential Equations', 'Common 1B'], ['Sat', 1, 'Differential Equations', 'Common 1B'],
    ]),
  },
  {
    id: 'f8', name: 'Prof. Farah Siddiqui', dept: 'Physics', designation: 'Assistant Professor',
    cabin: 'Main Block · Ground Floor · G18', email: 'farah.phy@bmsce.ac.in',
    schedule: sched([
      ['Mon', 3, 'Engineering Physics', 'Common 1B'], ['Tue', 2, 'Engineering Physics', 'Common 1B'], ['Wed', 5, 'Physics Lab', 'Lab 1'], ['Wed', 6, 'Physics Lab', 'Lab 1'],
      ['Thu', 1, 'Engineering Physics', 'Common 1B'],
    ]),
  },
  {
    id: 'f9', name: 'Dr. Arjun Bhat', dept: 'Mechanical', designation: 'Professor',
    cabin: 'Engineering Block · 1st Floor · 130', email: 'arjun.me@bmsce.ac.in',
    schedule: sched([
      ['Mon', 2, 'Thermodynamics', 'ME 3A'], ['Tue', 3, 'Thermodynamics', 'ME 3A'], ['Wed', 3, 'Fluid Mechanics', 'ME 4A'],
      ['Thu', 4, 'Fluid Mechanics', 'ME 4A'], ['Fri', 2, 'Thermodynamics', 'ME 3A'],
    ]),
  },
]

export const departments = ['All', ...Array.from(new Set(faculty.map((f) => f.dept)))]
