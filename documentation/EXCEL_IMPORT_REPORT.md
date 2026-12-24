# BMSathi — Source Data Audit & Verified Java Import Report

> **Verification Note:** All counts below were produced by running the actual Java **`DataImportService`** (using **Apache POI 5.3.0** and **Apache PDFBox 3.0.3**) over both `BMSathi-main/server/data/` and `BMSathi-main/server/data/additional_uploads/` via a two-pass offline verification harness (with in-memory repository doubles matching the JDBC SQL semantics).  
> Live MySQL (`127.0.0.1:3306`) and `mvn` were not reachable/installed in this environment, so live MySQL writes, Spring Boot HTTP endpoints, and Vite production build (`client/node_modules` not installed) remain untested locally. When MySQL is started and `bmsathi-backend` runs, `StartupDataInitializer` and `POST /api/admin/import` execute this exact importer and record results in the `import_logs` MySQL table.

---

## 1. Baseline Source Files (`BMSathi-main/server/data/`)

| File | Sheet / Format | Found | Imported (Pass 1) | Duplicates | Invalid | Review | Errors | Target MySQL Table(s) | Notes |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | --- | --- |
| `fire-escape-plan.html` | HTML / JS geometry (8 PJ levels) | 297 | 297 | 0 | 0 | 0 | 0 | `campus_blocks`, `campus_floors`, `campus_rooms` | Schematic wall-plan layout (Ground + Floors 1–7). PG Block kept as 5-floor schematic placeholder (no fabricated rooms). |
| `Calendar.xlsx` | `Calendar + Holidays` | 55 | 55 | 0 | 0 | 3 | 0 | `academic_events`, `public_holidays` | 37 academic events + 18 public holidays. Section divider row skipped cleanly. 3 undated rows flagged for review. |
| `Calendar.xlsx` | `Notes` | 9 | — | — | — | — | 0 | Reference sheet only | Documents provenance of source dates. |
| `Clubs.xlsx` | `BMSCE Clubs` | 52 | 52 | 0 | 0 | 0 | 0 | `clubs` | Coordinators left empty where not provided (never fabricated). |
| `Courses.xlsx` | `Specializations` | 4 | 4 | 0 | 0 | 0 | 0 | `specializations` | Upserted by `spec_key`. |
| `Courses.xlsx` | `Semester Courses` | 67 | 67 | 0 | 0 | 6 | 0 | `subjects`, `semesters` | 6 rows lack course codes in source (preserved blank, flagged for review). |
| `Courses.xlsx` | `Elective Options` | 48 | 48 | 0 | 0 | 0 | 0 | `elective_options` | Linked by `slot_key` and `group_key`. |
| `Scholarships.xlsx` | `Filled Scholarship Data` | 50 | 50 | 0 | 0 | 11 | 0 | `scholarships`, `scholarship_eligibility`, `scholarship_documents` | 11 entries have no single parseable deadline (preserved as text, never invented). |
| `faculty_with_schedule.json` | JSON array (+ `faculty_emails.json`: 148 emails) | 191 | 186 | 3 | 2 | 90 | 0 | `faculty`, `faculty_cabins`, `timetables` | 1,607 timetable slots imported. 2 entries lack names (`invalid=2`, incl. `_id: 169`). 3 duplicate-name entries skipped by `existsByExternalIdOrName` (pre-existing baseline rule, e.g. two distinct `Anusha V` / `Veena R` records). |

---

## 2. Additional Uploads (`BMSathi-main/server/data/additional_uploads/`)

| File | Sheet / Format | Found | Imported (Pass 1) | Duplicates | Invalid | Review | Enriched (blank fields only) | Errors | Action & Data Notes |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `Academic_Calendars_2026-27_New_Workbook.xlsx` | `VII Semester` | 28 | **28** | 0 | 0 | 4 | 0 | 0 | **ALL 28 `VII Semester` 2026–27 events imported** into `academic_events` (previously missing from `Calendar.xlsx`). 4 undated/relative rows preserved without inventing dates. |
| `Academic_Calendars_2026-27_New_Workbook.xlsx` | `III & V Semesters` | 31 | 0 | **31** | 0 | 6 | 0 | 0 | All matched existing `Calendar.xlsx` rows (normalized title/tentative/group check). |
| `Academic_Calendars_2026-27_New_Workbook.xlsx` | `I Semester` | 28 | 0 | **28** | 0 | 7 | 0 | 0 | All matched existing `Calendar.xlsx` rows. |
| `BMSCE_Clubs_Cleaned.xlsx` | `All Clubs` (`Important Clubs`: 20 subset, `Review Notes`: 8) | 53 | **1** | **52** | 0 | 8 | **52** | 0 | **Imported 1 new club: `Gradient Student Club`** (with review note: *"Possible duplicate/related Gradient entry; confirm whether these are one club"*). Filled blank `priority` (`Important` / `Other`) and `review_notes` on existing clubs. **Did NOT overwrite** existing valid Instagram links for `GDG (Google Developer Groups)` (`gdg_bmsce`), `Manusmaran` (`manusmaran_bmsce`), or `Protocol` (`protocol_bmsce`) where the cleaned file contained search-page or shared URLs. |
| `Courses.xlsx` | Excel (5 sheets) | 0 | 0 | **1 (file)** | 0 | 0 | 0 | 0 | **SHA-256 byte-for-byte identical** (`127C3836...7CA99A`) to `server/data/Courses.xlsx`. Skipped safely. |
| `cse department all the faculty timetable.pdf` | PDF (193 pages, 177,213 chars extractable text) | 188 | **1** | **187** | 0 | 5 | **7** | 0 | Parsed via **Apache PDFBox 3.0.3** (`setSortByPosition(true)`). **Imported 1 new faculty: `Prof. Harsha Matadhikari [HSM]`** (page 125; schedule grid empty on source page, cabin/email/mobile not fabricated). Filled **7** missing `department`/`short_code` fields (e.g. `Namratha M`, `Rajeshwari Madli`, `Prameetha Pai`, `Bhavani K`, `Indra R`, `Vagdevi V`). Skipped placeholder row `Prof. NF [NF] CLUSTER B` (page 139). Flagged 4 blank-header template pages `[127, 170, 181, 182]` for manual review. |
| `fire-escape-plan.html` | HTML floor plans (9,104 bytes) | 0 | 0 | **1 (file)** | 0 | 1 | 0 | 0 | Older/less-detailed schematic than baseline `server/data/fire-escape-plan.html` (11,820 bytes); omits room numbers and states *"The third floor is not included."* Existing PJ Block rooms were **NOT overwritten**. |
| `Public_Holidays_2027.xlsx` | `Public Holidays 2027` | 18 | 0 | **18** | 0 | 0 | 0 | 0 | Header detected at row 3 (`SL. NO. \| DATE \| DAYS \| PUBLIC HOLIDAYS`). All 18 holidays matched existing `public_holidays`. Weekly-off rule preserved: *"All Sundays, 2nd Saturdays, and 4th Saturdays are holidays."* |
| `staff_directory_cleaned.xlsx` | `Staff Directory` (`Notes`: 2 rows) | 151 | 0 | **151** | 0 | 30 | **21** | 0 | All 151 matched existing faculty by short code / normalized name. Enriched **21 missing `cabin_number` fields** (`5th FL` for 16 APS Block faculty + `Tutorial 1` for 5 faculty) without overwriting any existing valid values. |

---

## 3. Pass 1 Final Combined Counts (In-Memory Verification)

| Dataset | Final Count | Notes |
| --- | ---: | --- |
| Campus Rooms (`PJ Block`) | **297** | PG Block remains 5 schematic placeholder floors with 0 fabricated rooms |
| Academic Events | **65** | 37 baseline + **28 new `VII Semester` events** |
| Public Holidays | **18** | All 2027 (note weekly offs: Sundays, 2nd & 4th Saturdays) |
| Clubs | **53** | 52 baseline + **1 new (`Gradient Student Club`)**; 20 marked `Important` |
| Subjects / Electives / Specializations | **67 / 48 / 4** | Unchanged (duplicate `Courses.xlsx` skipped) |
| Scholarships | **50** | Unchanged |
| Faculty / Timetable Slots | **187 / 1,607** | **0 missing departments** (down from 7); **67 missing cabins** (down from 91) |

---

## 4. Pass 2 Idempotency Verification

Re-running `DataImportService.importAllFromDataDir(false, "verify-pass-2")` immediately after Pass 1 produced:

- **Total records imported in Pass 2:** `0`
- **Total errors in Pass 2:** `0`
- **Existing valid Instagram links preserved:** `GDG`, `Manusmaran`, `Protocol` ✅
- **No existing valid data overwritten or deleted:** ✅

---

## 5. Bugs Caught & Fixed During Verification

1. **`Public_Holidays_2027.xlsx` header detection**: `findHeaderRow` previously matched the title banner row (`PUBLIC HOLIDAYS LIST - 2027`, row 0) instead of row 3 (`SL. NO. | DATE | DAYS | PUBLIC HOLIDAYS`). Fixed with `findHeaderRowWithTokens(sheet, 10, "public holidays", "date")`.
2. **`"vii semester"` substring collision**: `CalendarRepository.eventExistsForGroup` checked `.contains("i semester")`, which falsely matched `"vii semester"`. Fixed to exact `.equals("i semester")`, recovering all 3 previously skipped `VII Semester` events (25 → **28**).
3. **Faculty name normalization for `"Dr. MR"` and `"Veena R [VR] MCA"`**: `\bmr\b` stripped `"MR"` from `"Dr. MR"` down to an empty string, breaking Pass 2 idempotency. Fixed title stripping to start-of-string only (`^(dr|prof|mr|ms|mrs)\.?\s+`) and trailing department tag stripping (`mca|csds|aiml|aids|cse|ise|ece|eee|cv`).
4. **Placeholder row in faculty PDF**: Page 139 (`Prof. NF [NF] CLUSTER B`) is now skipped and logged in `needsReview` rather than imported as a fake faculty member.

---

## 6. Future Files in `additional_uploads/`

Any future `.xlsx` or `.pdf` file dropped into `BMSathi-main/server/data/additional_uploads/` is automatically detected by sheet names and column headers (no filename hardcoding required) when:
- the Spring Boot backend starts (`StartupDataInitializer`), or
- an Admin clicks **Run Full Import** (`POST /api/admin/import`), or
- an Admin uploads a file directly in **Admin Console → Excel / PDF Import** (`POST /api/admin/upload-excel` with `targetType=auto`, or `POST /api/admin/upload-pdf`).

Run `database/03_migration_additional_uploads.sql` once on any existing MySQL database to add the nullable `clubs.priority` and `clubs.review_notes` columns without deleting or overwriting existing records.
