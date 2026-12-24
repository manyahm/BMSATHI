const fs = require('fs');
const path = require('path');
const XLSX = require('xlsx');

const DATA_DIR = path.join(__dirname);

function excelSerialToIso(serial) {
  if (typeof serial !== 'number' || Number.isNaN(serial)) return null;
  const ms = Date.UTC(1899, 11, 30) + Math.round(serial) * 86400000;
  return new Date(ms).toISOString().slice(0, 10);
}

function mapCalendarType(rawType, title) {
  if (rawType === 'Public Holiday') return 'holiday';
  const t = String(title || '').toLowerCase();
  if (/\bcie\b|test\s*[i123]/i.test(t)) return 'cie';
  if (/\bsee\b|semester end/i.test(t)) return 'see';
  return 'event';
}

function mapClubIcon(category, name) {
  const s = `${category || ''} ${name || ''}`.toLowerCase();
  if (/(code|coding|software|computer|ieee|ai|intelligence|cyber|data)/.test(s)) return 'code';
  if (/(robot|auto|aero|space|astronomy|mech|electro|sensor|circuit|civil)/.test(s)) return 'cog';
  if (/(music|dance|cultural|theatre|fashion|kannada)/.test(s)) return 'music';
  if (/(photo|camera|multimedia|film)/.test(s)) return 'camera';
  if (/(literary|debate|quiz|mun|model united|writing)/.test(s)) return 'feather';
  if (/(entrepreneur|business|management|startup|ecell|e-cell|alumni)/.test(s)) return 'rocket';
  if (/(sport|adventure|outdoor|gaming)/.test(s)) return 'award';
  return 'users';
}

function parseScholarshipDeadline(text) {
  const raw = String(text || '').trim();
  if (!raw) return { parsedDeadline: null, status: 'check-portal' };
  const low = raw.toLowerCase();

  const match = raw.match(/(\d{1,2})[-/\s]([A-Za-z]{3,9})[-/\s](\d{4})/);
  let parsedDeadline = null;
  if (match) {
    const dt = new Date(`${match[1]} ${match[2]} ${match[3]} 12:00:00 UTC`);
    if (!Number.isNaN(dt.getTime())) {
      parsedDeadline = dt.toISOString().slice(0, 10);
    }
  }

  if (/\bclosed\b/.test(low) && !/\bextended\b/.test(low) && !/31-dec|31-jan/i.test(low)) {
    return { parsedDeadline, status: 'closed' };
  }
  if (parsedDeadline) {
    const days = Math.ceil((new Date(`${parsedDeadline}T23:59:59Z`) - Date.now()) / 86400000);
    if (days < 0) return { parsedDeadline, status: 'closed' };
    if (days <= 30) return { parsedDeadline, status: 'closing-soon' };
    return { parsedDeadline, status: 'open' };
  }
  return { parsedDeadline: null, status: 'open' };
}

function splitDocsList(raw) {
  if (!raw) return [];
  return String(raw)
    .split(/,|;|\band\b/i)
    .map((s) => s.trim().replace(/\.$/, ''))
    .filter((s) => s.length > 1)
    .slice(0, 10);
}

function buildCalendarRecords() {
  const wb = XLSX.readFile(path.join(DATA_DIR, 'Calendar.xlsx'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets['Calendar + Holidays'], { defval: null });
  const records = [];

  for (const row of rows) {
    const title = row['Event / Holiday'];
    const rawType = row['Type'];
    if (!title || !rawType) continue;

    const startDate = excelSerialToIso(row['Start Date']);
    const endDate = excelSerialToIso(row['End Date']) || startDate;

    records.push({
      title: String(title).trim(),
      type: mapCalendarType(rawType, title),
      rawType: String(rawType).trim(),
      appliesTo: row['Applies To'] ? String(row['Applies To']).trim() : 'All',
      month: row['Month'] ? String(row['Month']).trim() : '',
      day: row['Day'] ? String(row['Day']).trim() : '',
      days: row['Days'] ? String(row['Days']).trim() : '',
      startDate,
      endDate,
      originalDateText: row['Original Date Text (calendar)'] ? String(row['Original Date Text (calendar)']).trim() : '',
      note: row['Note'] ? String(row['Note']).trim() : '',
      undated: !startDate,
    });
  }
  return records;
}

function buildClubsRecords() {
  const wb = XLSX.readFile(path.join(DATA_DIR, 'Clubs.xlsx'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets['BMSCE Clubs'], { defval: null });
  return rows
    .filter((r) => r['Club Name'])
    .map((r, idx) => {
      const name = String(r['Club Name']).trim();
      const category = r['Category'] ? String(r['Category']).trim() : 'Student Club';
      return {
        sno: idx + 1,
        name,
        category,
        description: r['Description'] ? String(r['Description']).trim() : '',
        instagramLink: r['Instagram Link'] ? String(r['Instagram Link']).trim() : '',
        icon: mapClubIcon(category, name),
      };
    });
}

function buildCoursesData() {
  const wb = XLSX.readFile(path.join(DATA_DIR, 'Courses.xlsx'));
  const semRows = XLSX.utils.sheet_to_json(wb.Sheets['Semester Courses'], { defval: null });
  const optRows = XLSX.utils.sheet_to_json(wb.Sheets['Elective Options'], { defval: null });
  const specRows = XLSX.utils.sheet_to_json(wb.Sheets['Specializations'], { defval: null });

  const courses = semRows
    .filter((r) => r['COURSE NAME'])
    .map((r) => ({
      groupKey: r['GROUP KEY'],
      group: r['GROUP'],
      year: r['YEAR'],
      semester: r['SEMESTER'],
      cycle: r['CYCLE'],
      frontendTab: r['FRONTEND TAB'],
      sno: r['S.NO'],
      slotKey: r['SLOT KEY'],
      courseCode: r['COURSE CODE'] ? String(r['COURSE CODE']).trim() : '',
      courseName: String(r['COURSE NAME']).trim(),
      note: r['NOTE'] ? String(r['NOTE']).trim() : '',
      credits: Number(r['CREDITS']) || 0,
      category: r['CATEGORY'] ? String(r['CATEGORY']).trim() : '',
      type: r['TYPE'] ? String(r['TYPE']).trim() : 'core',
      nonCredit: r['NON-CREDIT'] === 'Y',
      lateralEntryOnly: r['LATERAL ENTRY ONLY'] === 'Y',
    }));

  const sem4Ncmc = optRows.filter((r) => r['SLOT KEY'] === 'sem-4-11' && r['OPTION NAME']);
  const sem3Ncmc = sem4Ncmc.map((r, i) => ({
    slotKey: 'sem-3-09',
    groupKey: 'sem-3',
    electiveSlot: 'Non-Credit Mandatory Course (NCMC)',
    selectionRule: 'Select one',
    optionNo: i + 1,
    spec: '',
    specialization: '',
    optionCode: '',
    optionName: String(r['OPTION NAME']).replace(/-2\b/g, '-1'),
    remarks: 'Code not provided',
  }));

  const electiveOptions = [
    ...optRows
      .filter((r) => r['SLOT KEY'] && r['SLOT KEY'] !== 'sem-3-09')
      .map((r) => ({
        slotKey: r['SLOT KEY'],
        groupKey: r['GROUP KEY'],
        electiveSlot: r['ELECTIVE SLOT'] || '',
        selectionRule: r['SELECTION RULE'] || '',
        optionNo: r['OPTION NO'],
        spec: r['SPEC'] || '',
        specialization: r['SPECIALIZATION'] || '',
        optionCode: r['OPTION CODE'] || '',
        optionName: r['OPTION NAME'] || '',
        remarks: r['REMARKS'] || '',
      })),
    ...sem3Ncmc,
  ];

  const specializations = specRows
    .filter((r) => r['KEY'])
    .map((r) => ({
      key: String(r['KEY']).trim(),
      specialization: String(r['SPECIALIZATION']).trim(),
    }));

  return { courses, electiveOptions, specializations };
}

function buildScholarshipsRecords() {
  const wb = XLSX.readFile(path.join(DATA_DIR, 'Scholarships.xlsx'));
  const rows = XLSX.utils.sheet_to_json(wb.Sheets['Filled Scholarship Data'], { defval: null });

  return rows
    .filter((r) => r['Scholarship Name'])
    .map((r) => {
      const catRaw = String(r['Category (Government/Private)'] || 'Government').trim();
      const { parsedDeadline, status } = parseScholarshipDeadline(r['Last Date to Apply']);
      return {
        sno: r['S. No.'],
        name: String(r['Scholarship Name']).trim(),
        category: catRaw,
        type: catRaw.toLowerCase().includes('private') ? 'private' : 'government',
        provider: r['Provider / Department'] ? String(r['Provider / Department']).trim() : '',
        scholarshipType: r['Scholarship Type'] ? String(r['Scholarship Type']).trim() : '',
        admissionType: r['Admission Type (KCET/DCET/Both)'] ? String(r['Admission Type (KCET/DCET/Both)']).trim() : '',
        eligibleCategory: r['Eligible Student Category'] ? String(r['Eligible Student Category']).trim() : '',
        genderCriteria: r['Gender Criteria'] ? String(r['Gender Criteria']).trim() : '',
        incomeLimit: r['Family Income Limit'] ? String(r['Family Income Limit']).trim() : '',
        eligibility: r['Other Eligibility Criteria'] ? String(r['Other Eligibility Criteria']).trim() : '',
        amount: r['Scholarship Amount / Benefits'] ? String(r['Scholarship Amount / Benefits']).trim() : '',
        startDate: r['Application Start Date'] ? String(r['Application Start Date']).trim() : '',
        lastDate: r['Last Date to Apply'] ? String(r['Last Date to Apply']).trim() : '',
        parsedDeadline,
        status,
        documents: splitDocsList(r['Required Documents']),
        requiredDocumentsText: r['Required Documents'] ? String(r['Required Documents']).trim() : '',
        applicationLink: r['Official Application Link'] ? String(r['Official Application Link']).trim() : '',
        notificationLink: r['Official Notification Link'] ? String(r['Official Notification Link']).trim() : '',
        renewalAvailable: r['Renewal Available?'] ? String(r['Renewal Available?']).trim() : '',
        priorityTier: r['Priority Tier'] ? String(r['Priority Tier']).trim() : '',
        scope: r['Scope'] ? String(r['Scope']).trim() : '',
        verificationStatus: r['Verification Status'] ? String(r['Verification Status']).trim() : '',
      };
    });
}

function buildFacultyRecords() {
  const raw = JSON.parse(fs.readFileSync(path.join(DATA_DIR, 'faculty_with_schedule.json'), 'utf8'));
  let emailMap = {};
  const emailPath = path.join(DATA_DIR, 'faculty_emails.json');
  if (fs.existsSync(emailPath)) {
    try {
      emailMap = JSON.parse(fs.readFileSync(emailPath, 'utf8'));
    } catch {
      emailMap = {};
    }
  }
  return raw.map((f) => ({
    ...f,
    name: f.name || f.name_in_timetable || f.name_in_directory || `Faculty #${f._id}`,
    department: f.department || 'Computer Science & Engineering',
    email: f.email || emailMap[String(f._id)] || '',
    schedule: Array.isArray(f.schedule) ? f.schedule : [],
  }));
}

function buildNotesLinks() {
  return [
    {
      order: 1,
      name: 'BMSCE Official Syllabus & Scheme',
      blurb: 'Official BMS College of Engineering curriculum, scheme, and syllabus archive.',
      url: 'https://bmsce.ac.in/home/Syllabus',
    },
    {
      order: 2,
      name: 'SkipXam',
      blurb: 'Previous year question papers, solved notes, and quick exam revision material.',
      url: 'https://skipxam.com',
    },
    {
      order: 3,
      name: 'NoteGo',
      blurb: 'Student-shared handwritten and typed notes organised by subject (update URL via Admin if changed).',
      url: '#',
    },
  ];
}

module.exports = {
  buildCalendarRecords,
  buildClubsRecords,
  buildCoursesData,
  buildScholarshipsRecords,
  buildFacultyRecords,
  buildNotesLinks,
};
