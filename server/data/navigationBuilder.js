// Builds structured floor-plan documents from the updated BMSCE PJ Block (fire-escape-plan.html) geometry.
// All 8 floors (Ground through Seventh) now use the unified 1000x640 wide layout with exact snapping.
const NAVIGATION_LAYOUT_VERSION = '2026-12-pj-wide-v2';

const GRID_RECTS = [
  [26, 26, 140, 80], [26, 112, 140, 80], [26, 220, 140, 80],
  [192, 90, 100, 100], [300, 90, 100, 100], [406, 90, 92, 100],
  [524, 86, 60, 50], [524, 142, 60, 50], [590, 30, 95, 160],
  [690, 30, 115, 160], [842, 30, 132, 80], [842, 116, 132, 76],
  [842, 220, 132, 86], [192, 222, 115, 80], [192, 306, 115, 100],
  [312, 222, 185, 80], [312, 306, 185, 100], [524, 222, 110, 70],
  [524, 296, 110, 110], [640, 222, 170, 70], [640, 296, 170, 110],
  [192, 436, 170, 80], [192, 520, 170, 80], [26, 520, 140, 76],
  [26, 436, 140, 76], [524, 436, 90, 70], [524, 510, 90, 80],
  [622, 436, 190, 160], [842, 436, 132, 80], [842, 520, 132, 70],
  [440, 436, 56, 70],
];

const STAIRS_RECTS = [
  [225, 24, 70, 38],
  [543, 24, 50, 56],
  [755, 24, 60, 48],
  [20, 352, 100, 48],
  [372, 436, 64, 100],
  [872, 352, 100, 48],
];

const CORRIDOR_RECTS = [
  [20, 198, 960, 16],
  [20, 412, 960, 16],
  [171, 20, 16, 590],
  [502, 20, 16, 590],
  [820, 20, 16, 590],
];

const OUTLINE_PATH = 'M20 20H297V80H543V20H980V600Q820 625 700 600T400 605Q250 640 20 600Z';

const SX0 = [[20, 26], [187, 192], [518, 524], [836, 842]];
const SX1 = [[171, 166], [502, 497], [820, 815], [980, 974]];
const SY0 = [[20, 26], [214, 220], [428, 436]];
const SY1 = [[198, 192], [412, 406], [600, 596]];

function pm(v, A, B) {
  let i = 1;
  while (i < A.length - 1 && v > A[i]) i++;
  return B[i - 1] + ((v - A[i - 1]) * (B[i] - B[i - 1])) / (A[i] - A[i - 1]);
}

function snap(v, T) {
  for (let i = 0; i < T.length; i++) {
    if (Math.abs(v - T[i][0]) <= 9) return T[i][1];
  }
  return v;
}

function mapWideRect(r, mx, my) {
  const x0 = snap(pm(r[0], mx[0], mx[1]), SX0);
  const x1 = snap(pm(r[0] + r[2], mx[0], mx[1]), SX1);
  const y0 = snap(pm(r[1], my[0], my[1]), SY0);
  const y1 = snap(pm(r[1] + r[3], my[0], my[1]), SY1);
  return [Math.round(x0), Math.round(y0), Math.round(x1 - x0), Math.round(y1 - y0), r[4], r[5] || null];
}

const GROUND_WIDE = {
  mx: [[0, 1000], [0, 1000]],
  my: [[0, 640], [0, 640]],
  r: [
    [20, 20, 75, 86, 'G.toilet'], [20, 110, 75, 84, 'L.toilet'], [99, 20, 72, 86, 'Water dispenser'], [99, 110, 72, 84, 'Store'],
    [20, 218, 151, 126, 'Dining'],
    [187, 84, 315, 110, 'Auditorium 2 · Seminar Hall (cap. 178)'],
    [187, 218, 315, 190, 'Auditorium 1 · Seminar Hall (cap. 284)'],
    [20, 432, 151, 56, 'Vice Principal'], [20, 492, 100, 108, 'VIP ante room'], [124, 492, 47, 44, 'Record room'], [124, 540, 47, 60, 'Director cabin'],
    [187, 432, 110, 168, '40-cap board room'], [301, 432, 67, 168, '20 board room'], [440, 436, 56, 70, 'Lifts'], [440, 510, 62, 90, 'Lift lobby'],
    [600, 24, 150, 56, 'Ramp (1:8)', 'c'], [524, 88, 60, 106, 'Lifts'], [588, 88, 70, 106, 'Electrical room'], [662, 88, 95, 106, 'Account section'], [761, 88, 55, 106, 'G.toilet / L.toilet'],
    [522, 218, 150, 190, 'Lobby'], [540, 330, 110, 72, 'Lounge'], [545, 222, 62, 52, 'UPS room'], [610, 222, 62, 52, 'Battery'],
    [676, 218, 56, 56, '8 pax meeting room'], [736, 218, 80, 56, 'Open pantry'], [676, 280, 44, 70, 'G.toilet / L.toilet'], [676, 354, 44, 54, 'First aid'], [724, 280, 92, 128, 'Offices'],
    [524, 432, 60, 138, 'Waiting / Reception'], [588, 432, 140, 90, 'Reception'], [588, 526, 140, 44, 'Offices'],
    [840, 20, 64, 64, 'Pantry'], [908, 20, 72, 64, 'Clean room'], [840, 88, 92, 106, 'Inc. Center 19'], [936, 88, 44, 50, 'Lab'], [936, 142, 44, 52, 'Lab'],
    [840, 218, 92, 60, 'Inc. Center 20'], [936, 218, 44, 60, 'Meeting room'], [840, 282, 140, 66, 'Inc. Center 12 / 13'],
    [840, 432, 140, 80, 'Establishment (Inc. 05, 03)'], [840, 516, 66, 84, 'Inc. Center 01'], [910, 516, 70, 84, 'Inc. Center 02'],
  ],
};

const THIRD_WIDE = {
  mx: [[0, 1000], [0, 1000]],
  my: [[0, 640], [0, 640]],
  r: [
    [20, 20, 151, 84, 'Class room 305'], [20, 108, 151, 86, 'Class room 304'], [20, 218, 151, 130, 'Class room 303'], [20, 432, 151, 80, 'Class room 302'], [20, 516, 151, 84, 'Class room 301'],
    [187, 84, 70, 56, 'G.toilet'], [187, 142, 70, 52, 'L.toilet'],
    [262, 84, 58, 110, 'Tutorial 307'], [322, 84, 58, 110, 'Tutorial 303'], [382, 84, 58, 110, 'Tutorial 302'], [442, 84, 58, 110, 'Tutorial 301'],
    [187, 218, 135, 46, 'G.toilet'], [326, 218, 40, 46, 'AHU'], [370, 218, 44, 46, 'Staff'], [416, 218, 29, 46, 'Sec.'], [448, 218, 50, 46, 'Dean'],
    [192, 270, 50, 38, 'Staff'], [246, 270, 46, 38, 'Staff'], [296, 270, 46, 38, 'Staff'], [192, 312, 50, 38, 'Staff'], [246, 312, 46, 38, 'Staff'], [296, 312, 46, 38, 'Staff'],
    [346, 268, 152, 82, 'Cut out', 'c'],
    [187, 356, 135, 50, 'L.toilet'], [326, 356, 40, 50, 'AHU'], [370, 356, 44, 50, 'Staff'], [418, 356, 80, 50, 'Dept. office'],
    [192, 432, 54, 40, 'Staff'], [192, 474, 54, 40, 'Staff'], [192, 516, 54, 40, 'Staff'], [192, 558, 54, 38, 'Staff'],
    [250, 436, 27, 52, 'Staff'], [279, 436, 27, 52, 'Staff'], [250, 490, 27, 52, 'Staff'], [279, 490, 27, 52, 'Staff'],
    [320, 436, 50, 46, 'Staff'], [320, 486, 50, 52, 'Staff'], [320, 542, 50, 54, 'Staff'],
    [440, 436, 56, 70, 'Lifts 24P'],
    [546, 136, 38, 58, 'Lifts 24P'], [588, 136, 60, 58, 'Elec. room'], [598, 26, 52, 106, 'Store room'], [654, 26, 102, 168, 'Seminar (120)'], [762, 76, 54, 64, 'G.toilet'], [762, 142, 54, 52, 'L.toilet'],
    [524, 218, 43, 50, 'Staff'], [569, 218, 35, 50, 'Staff'], [608, 218, 41, 50, 'Staff'], [690, 218, 124, 50, 'G.toilet'],
    [526, 274, 162, 80, 'Cut out', 'c'], [692, 274, 82, 32, 'Research scholar'], [692, 310, 122, 44, 'Dispatch library'],
    [526, 358, 53, 48, 'HOD'], [583, 358, 24, 48, 'Sec.'], [609, 358, 42, 48, 'Staff'], [692, 358, 92, 48, 'L.toilet'], [788, 358, 28, 48, 'Janitor'],
    [526, 438, 44, 34, 'Staff'], [526, 474, 44, 34, 'Staff'], [572, 436, 114, 140, 'Lab 304 (47)'],
    [690, 436, 126, 52, 'Lab 303 (34)'], [690, 490, 126, 48, 'Lab 302 (34)'], [690, 540, 126, 56, 'Lab 301 (34)'],
    [840, 20, 140, 84, 'Class room 306 (66)'], [840, 108, 140, 86, 'Class room 307 (66)'], [840, 218, 140, 130, 'Class room 308 (66)'], [840, 432, 140, 80, 'Class room 305 (66)'], [840, 516, 140, 84, 'Class room 304 (66)'],
  ],
};

const FLOOR_SPECS = [
  {
    floorKey: 'Ground',
    floorNumber: 0,
    floorName: 'Ground Floor',
    department: 'Auditoriums · Reception · Board Rooms · Incubation Centre',
    mode: 'wide',
    viewBox: '0 0 1000 640',
    wideSpec: GROUND_WIDE,
  },
  {
    floorKey: 'First',
    floorNumber: 1,
    floorName: 'First Floor',
    department: 'Library · Digital Library · Reading Hall · Language Lab · Studio',
    mode: 'grid',
    viewBox: '0 0 1000 640',
    extraLabels: [{ x: 420, y: 54, text: 'Terrace' }],
    labels: '|||G.toilet / L.toilet|Group study|Lockers|Lift|Electrical room|Book bank & evening college resources|Sitting (33)|Language lab|||Study area|Study area||Studio|Book stall|AHU|||Coordinator / Librarian|Study area (88)|Study area|Study area|Periodicals|Cut out below|Reading hall (88)|Digital library (116)|Breakout space|Lifts'.split('|'),
  },
  {
    floorKey: 'Second',
    floorNumber: 2,
    floorName: 'Second Floor',
    department: 'Classrooms 201–220 · Faculty Cabins · Dean & HOD',
    mode: 'grid',
    viewBox: '0 0 1000 640',
    labels: 'Class room 208|Class room 207|Class room 206|G.toilet / L.toilet|Class room 209|Class room 210|Lift|Elec. room|Class room 207|Class room 211 / 212|Class room 213|Class room 214|Class room 215|G.toilet|L.toilet / Staff|Staff / Sec / Dean|Cut out|Staff|Cut out|Staff / G.toilet|HOD / Sec / L.toilet|Class room 201 / 202|Class room 203|Class room 204|Class room 205|Staff|Staff|Class room 218 / 219 / 220|Class room 216|Class room 217|Lifts'.split('|'),
  },
  {
    floorKey: 'Third',
    floorNumber: 3,
    floorName: 'Third Floor',
    department: 'Classrooms 301–308 · Tutorials · Labs 301–304 · Seminar (120)',
    mode: 'wide',
    viewBox: '0 0 1000 640',
    wideSpec: THIRD_WIDE,
  },
  {
    floorKey: 'Fourth',
    floorNumber: 4,
    floorName: 'Fourth Floor',
    department: 'CSE & PG Labs · Classrooms 401–408 · Seminar Hall',
    mode: 'grid',
    viewBox: '0 0 1000 640',
    labels: 'Class room 405|Class room 404|Class room 403|Staff G.toilet / L.toilet|PG Lab 11 (20)|PG Lab 10 (20)|Lift|Electrical room||Seminar (150)|Class room 406|Class room 407|Class room 408|G.toilet|Tutorial (36)|Staff|Cutout|Staff|Cutout|Staff / G.toilet|Research Scholars (14)|Staff|Staff|Class room 401|Class room 402|HOD / Sec|Lab 08 (30)|Labs 04–06 (34)|Lab 02 / 03 (40)|Lab 01 (40)|Lifts'.split('|'),
  },
  {
    floorKey: 'Fifth',
    floorNumber: 5,
    floorName: 'Fifth Floor',
    department: 'Project & UG Labs · Classrooms 501–508 · Seminar Hall',
    mode: 'grid',
    viewBox: '0 0 1000 640',
    labels: 'Class room 501|Class room 502|Class room 503|Staff G.toilet / L.toilet|PG Lab 11|PG Lab 10 (20)|Lift|Electrical room||Seminar (150)|Class room 506|Class room 507|Class room 508|G.toilet|Tutorial (36)|Staff|Cutout|Staff|Cutout|Staff / G.toilet|Research Scholars (14)|Lab 502|Lab 501|Class room 505|Class room 504|HOD / Sec|Staff|Project Lab 503|Class room||Lifts'.split('|'),
  },
  {
    floorKey: 'Sixth',
    floorNumber: 6,
    floorName: 'Sixth Floor',
    department: 'AI Labs · Communication & Electronics Labs · Classrooms 601–607',
    mode: 'grid',
    viewBox: '0 0 1000 640',
    labels: 'Class room 607|Class room 606|Class room 605|Staff G.toilet / L.toilet|Library|Meeting room|Lift|Electrical room|Lab 11 (20)|Seminar (100)|Class room 601|Class room 602|Class room 603|G.toilet|Tutorial (36)|Staff|Cutout / AC shaft|Staff|Cutout|Staff / G.toilet|AI Lab (24)|Communication Lab 2|Communication Lab 1|Electronic Circuits Lab|Class room 604|HOD|Staff|AI Lab (52)|AI Lab (55)|Digital Electronics Circuits Lab|Lifts'.split('|'),
  },
  {
    floorKey: 'Seventh',
    floorNumber: 7,
    floorName: 'Seventh Floor',
    department: 'Computer Lab · AI Labs · Library · Seminar Hall',
    mode: 'grid',
    viewBox: '0 0 1000 640',
    labels: 'Class room (66)|Class room (66)|Class room (66)|Staff G.toilet / L.toilet|Computer Lab (60)|Meeting room|Lift|Electrical room|Lab 11 (20)|Seminar (100)|Class room 03|Class room 02|Class room 01|G.toilet|Tutorial (36)|Staff|Cutout|Staff|Cutout|Staff / G.toilet|AI Lab (24)|Staff|Staff|Library|Class room (66)|Staff|Staff|AI Lab (52)|AI Lab (55)||Lifts'.split('|'),
  },
];

function classifyRoom(label, kind) {
  if (!label) return 'empty';
  if (kind === 'c') return 'cut';
  if (kind === 's') return 'util';
  const s = label.toLowerCase();
  if (/(toilet|lift|elec|ups|battery|cutout|cut out|store|pantry|dining|terrace|lockers|stairs|ahu|janitor|water dispenser|first aid)/.test(s)) return 'util';
  if (/(lab|workshop|studio|clean room|inc\.|incubation)/.test(s)) return 'lab';
  if (/(seminar|auditorium|board room|conference|meeting|lounge|breakout)/.test(s)) return 'hall';
  if (/(hod|principal|director|dean|account|reception|coordinator|librarian|section|book|library|department|dept\.|offices|establishment|record|dispatch|waiting|lobby)/.test(s)) return 'office';
  if (/(staff|sec\.|research scholar)/.test(s)) return 'cabin';
  return 'class';
}

function extractRoomNo(label, floorNumber, idx) {
  if (!label) return '';
  const nums = label.match(/\b\d{2,3}(?:\s*\/\s*\d{2,3})*(?:–\d{2,3})?\b/);
  if (nums && !/\(\d+\)/.test(nums[0])) {
    const parenCheck = label.match(new RegExp(`\\(${nums[0].replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\)`));
    if (!parenCheck) return nums[0].replace(/\s+/g, '');
  }
  const short = label.replace(/\s*\([^)]*\)/g, '').trim();
  if (short.length <= 14) return short;
  return `F${floorNumber}-R${idx + 1}`;
}

const FLOOR_CABIN_RANGES = {
  2: '204–222',
  4: '401–421',
};

function enrichStaffLabel(label, floorNumber, type) {
  if (!label) return label;
  const range = FLOOR_CABIN_RANGES[floorNumber];
  if (!range) return label;
  const low = label.toLowerCase();
  if ((type === 'cabin' || /\bstaff\b/i.test(low)) && !/toilet/i.test(low) && !/\d{3}/.test(label)) {
    return `${label} (${range})`;
  }
  return label;
}

function buildNavigationFloors() {
  return FLOOR_SPECS.map((spec) => {
    const rooms = [];
    if (spec.mode === 'wide') {
      spec.wideSpec.r.forEach((raw, idx) => {
        const mapped = mapWideRect(raw, spec.wideSpec.mx, spec.wideSpec.my);
        const [x, y, width, height, rawLabel, kind] = mapped;
        const type = classifyRoom(rawLabel, kind);
        const label = enrichStaffLabel(rawLabel, spec.floorNumber, type);
        rooms.push({
          id: `${spec.floorKey.toLowerCase()}-${idx + 1}`,
          roomNo: extractRoomNo(label, spec.floorNumber, idx),
          label,
          type,
          kind: kind || null,
          x,
          y,
          width,
          height,
          interactive: Boolean(label),
        });
      });
    } else {
      GRID_RECTS.forEach((g, idx) => {
        const [x, y, width, height] = g;
        const rawLabel = (spec.labels[idx] || '').trim();
        const type = classifyRoom(rawLabel);
        const label = enrichStaffLabel(rawLabel, spec.floorNumber, type);
        rooms.push({
          id: `${spec.floorKey.toLowerCase()}-${idx + 1}`,
          roomNo: label ? extractRoomNo(label, spec.floorNumber, idx) : '',
          label: label || 'Unassigned Space',
          type,
          kind: null,
          x,
          y,
          width,
          height,
          interactive: Boolean(label),
        });
      });
    }

    return {
      blockId: 'pj-block',
      blockName: 'PJ Block (Platinum Jubilee Block)',
      floorKey: spec.floorKey,
      floorNumber: spec.floorNumber,
      floorName: spec.floorName,
      department: spec.department,
      mode: spec.mode,
      viewBox: spec.viewBox,
      clipOutline: spec.mode === 'wide',
      baseRect: null,
      outlinePath: OUTLINE_PATH,
      corridors: CORRIDOR_RECTS.map(([x, y, width, height]) => ({ x, y, width, height })),
      stairs: STAIRS_RECTS.map(([x, y, width, height]) => ({ x, y, width, height, label: 'Stairs' })),
      extraLabels: spec.extraLabels || [],
      layoutVersion: NAVIGATION_LAYOUT_VERSION,
      rooms,
    };
  });
}

module.exports = { buildNavigationFloors, NAVIGATION_LAYOUT_VERSION };
