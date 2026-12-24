// ⚠️ SAMPLE DATA — the layout, block names and rooms are placeholders.
// Replace with the real campus. x/y/w/h position each block on the SVG map (800 × 520).
// `entry` is the point on the road where the walking route ends.
// Room type: 'class' | 'lab' | 'cabin' | 'hall' | 'office' | 'util'

export const GATE = { x: 400, y: 500, label: 'Main Gate' }

const r = (no, name, type = 'class') => ({ no, name, type })

export const blocks = [
  {
    id: 'main', name: 'Main Block', x: 270, y: 60, w: 260, h: 150, entry: { x: 400, y: 210 },
    floors: [
      { label: 'Ground', dept: 'Administration & Basic Sciences', rooms: [r('G01', 'Principal’s Office', 'office'), r('G02', 'Admissions', 'office'), r('G12', 'Mathematics Cabins', 'cabin'), r('G18', 'Physics Cabins', 'cabin'), r('G21', 'Common Class 1A'), r('G22', 'Common Class 1B')] },
      { label: '1st', dept: 'Electronics & Communication', rooms: [r('101', 'ECE Seminar Hall', 'hall'), r('105', 'ECE Cabins', 'cabin'), r('110', 'ECE 5A'), r('111', 'ECE 6A'), r('112', 'DSP Lab', 'lab'), r('113', 'Electronics Lab', 'lab')] },
      { label: '2nd', dept: 'Electronics & Communication', rooms: [r('201', 'VLSI Lab', 'lab'), r('202', 'Embedded Lab', 'lab'), r('205', 'ECE 3B'), r('206', 'ECE 4A'), r('210', 'HoD Office', 'office')] },
    ],
  },
  {
    id: 'pg', name: 'PG Block', x: 560, y: 80, w: 160, h: 130, entry: { x: 640, y: 210 },
    floors: [
      { label: 'Ground', dept: 'PG Studies · Common', rooms: [r('G01', 'PG Office', 'office'), r('G03', 'Seminar Hall', 'hall'), r('G05', 'Reading Room', 'util'), r('G07', 'Washrooms', 'util')] },
      { label: '1st', dept: 'Computer Science & Engineering', rooms: [r('101', 'Project Lab', 'lab'), r('104', 'CSE 5A'), r('105', 'CSE 5B'), r('112', 'Faculty Cabins (CSE)', 'cabin'), r('118', 'Faculty Cabins (ISE)', 'cabin')] },
      { label: '2nd', dept: 'CSE · ISE', rooms: [r('201', 'Data Science Lab', 'lab'), r('202', 'AI Lab', 'lab'), r('204', 'HoD · CSE', 'office'), r('210', 'HoD · ISE', 'office'), r('212', 'Conference Room', 'hall')] },
    ],
  },
  {
    id: 'library', name: 'Library', x: 70, y: 80, w: 150, h: 130, entry: { x: 145, y: 210 },
    floors: [
      { label: 'Ground', dept: 'Central Library', rooms: [r('L01', 'Issue Counter', 'office'), r('L02', 'Reference Section'), r('L03', 'Newspapers & Journals')] },
      { label: '1st', dept: 'Central Library', rooms: [r('L11', 'Reading Hall', 'hall'), r('L12', 'Digital Library', 'lab'), r('L13', 'Group Study Rooms')] },
    ],
  },
  {
    id: 'eng', name: 'Engineering Block', x: 60, y: 300, w: 220, h: 140, entry: { x: 170, y: 300 },
    floors: [
      { label: 'Ground', dept: 'Mechanical Engineering', rooms: [r('G01', 'Workshop', 'lab'), r('G03', 'CAD Lab', 'lab'), r('G05', 'ME 3A'), r('G06', 'ME 4A')] },
      { label: '1st', dept: 'Mechanical Engineering', rooms: [r('130', 'Faculty Cabins', 'cabin'), r('134', 'HoD Office', 'office'), r('136', 'Thermal Lab', 'lab'), r('138', 'Fluids Lab', 'lab')] },
    ],
  },
  {
    id: 'canteen', name: 'Canteen', x: 296, y: 320, w: 74, h: 80, entry: { x: 333, y: 300 },
    floors: [{ label: 'Ground', dept: 'Food Court', rooms: [r('C1', 'Main Counter', 'util'), r('C2', 'Juice & Snacks', 'util'), r('C3', 'Seating Area', 'util')] }],
  },
  {
    id: 'audi', name: 'Auditorium', x: 440, y: 310, w: 130, h: 110, entry: { x: 505, y: 300 },
    floors: [{ label: 'Ground', dept: 'Events', rooms: [r('A1', 'Main Hall', 'hall'), r('A2', 'Green Room', 'util'), r('A3', 'Seminar Room', 'hall')] }],
  },
  {
    id: 'sports', name: 'Sports Ground', x: 600, y: 310, w: 150, h: 150, entry: { x: 675, y: 300 },
    floors: [{ label: 'Ground', dept: 'Sports', rooms: [r('S1', 'Cricket Ground', 'util'), r('S2', 'Basketball Court', 'util'), r('S3', 'Indoor Games Room', 'util')] }],
  },
]
