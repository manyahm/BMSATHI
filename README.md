# BMSathi — Full-Stack College Portal

**Migrated Stack:** `React + Vite → Java Spring Boot + Maven + JDBC (JdbcTemplate) + MySQL 8.0 + Google Gemini AI`

> Note: The original Node.js / Express / MongoDB backend inside `server/` is retained strictly as legacy reference and source-document storage (`server/data/`). The React frontend is now completely connected to the **Java Spring Boot + JDBC + MySQL** backend (`bmsathi-backend/`).

---

## 1. Project Structure

```text
BMSathi-main/
├── client/                     # Reused & enhanced React + Vite frontend
│   ├── src/pages/              # Home, Academics, Faculty, CampusMap (PJ + PG), Scholarships, Clubs, Chatbot, Profile, Login, Admin
│   ├── src/services/           # Centralized API service (api.js, data.js, sathi.js)
│   └── vite.config.js          # Dev proxy (/api -> http://localhost:5000)
├── bmsathi-backend/            # NEW Java Spring Boot 3.4.5 + Maven + JDBC + MySQL backend
│   ├── pom.xml
│   ├── Dockerfile
│   ├── .env.example
│   └── src/main/
│       ├── resources/application.properties
│       └── java/in/ac/bmsce/bmsathi/
│           ├── config/         # AppProperties, SecurityConfig (BCrypt + JWT + CORS)
│           ├── security/       # JwtUtil, JwtAuthFilter, AuthenticatedUser
│           ├── exception/      # ApiException, GlobalExceptionHandler
│           ├── dto/            # AuthDtos, ChatDtos
│           ├── repository/     # Pure Spring JdbcTemplate repositories (NO JPA / NO Hibernate)
│           ├── service/        # AuthService, DataImportService (Apache POI + PDFBox), PjBlockPlanBuilder, GeminiChatService, WebKnowledgeService
│           └── controller/     # 10 REST controllers
├── database/
│   ├── 01_schema.sql           # Normalized MySQL 8.0 schema (30 tables with PKs, FKs, indexes)
│   ├── 02_seed_base.sql        # Verified base roles, departments, PJ+PG blocks, PG schematic floors, facilities, semesters, study portals
│   └── 03_migration_additional_uploads.sql # Idempotent migration adding nullable clubs.priority & clubs.review_notes
├── documentation/
│   ├── API_DOCUMENTATION.md    # Complete REST API reference
│   ├── DEPLOYMENT_GUIDE.md     # Production hosting & environment guide
│   └── EXCEL_IMPORT_REPORT.md  # Verified Java Apache POI + PDFBox audit report (baseline + additional_uploads/)
└── server/data/                # Preserved original Excel, JSON, HTML & additional_uploads/ source files
```

---

## 2. Features

- **Home & Notice Board**: Live notices from MySQL, quick-access cards, Sathi AI shortcut.
- **Academics**: Departments, semesters, subjects, electives, specializations, study material links, academic calendar (including **I, III & V, and VII Semester** 2026–27 with semester filter chips), public holidays (with weekly-off rule note), SGPA & CGPA calculators.
- **Faculty Directory**: Verified faculty records enriched with `staff_directory_cleaned.xlsx` cabins (`5th FL`, `Tutorial 1`) and `cse department all the faculty timetable.pdf` (`Prof. Harsha Matadhikari [HSM]` + 7 missing departments/codes filled), emails, weekly timetable modal, search & filtering.
- **Interactive Campus Map**: Switch between **PJ Block** (Ground + Floors 1–7 from `fire-escape-plan.html`) and **PG Block** (5 floors — honestly marked as schematic placeholders until verified rooms are added by Admin). Includes room/cabin search, clickable room inspector, and MySQL-backed Campus Facilities directory.
- **Scholarships**: Government & private scholarships with normalized eligibility & documents tables, status badges, search & filters.
- **Clubs**: Searchable club directory (53 clubs incl. `Gradient Student Club`), `Important` priority filter & badge, transparent review notes where flagged in source spreadsheets, category filters, student **Request to Join** / withdraw backed by MySQL `club_members`, coordinators & announcements.
- **Authentication & Profile**: `@bmsce.ac.in` registration & login, BCrypt password hashing, signed JWT tokens, role-based access (`STUDENT` / `ADMIN`), editable `/profile` page persisted to MySQL.
- **Admin Console**: Full CRUD for departments, courses, calendar, faculty, campus map rooms (PJ + PG) & facilities, scholarships, clubs, notes, notices, user roles, `bmsce.ac.in` sync, and **Apache POI + PDFBox Excel/PDF importer** (scans both `server/data/` and `server/data/additional_uploads/` automatically, including future files) + audit logs.
- **Sathi AI Chatbot**: Google Gemini REST integration through Java backend (`GEMINI_API_KEY`), grounded in MySQL tables, chat history stored in MySQL, deep-links to campus map rooms, and a clearly labelled **Demo Mode** when `GEMINI_API_KEY` is not set.

---

## 3. Prerequisites (Windows)

- **Java 21+** (JDK 27 is installed on this machine; `pom.xml` targets Java 21 bytecode via `<maven.compiler.release>21</maven.compiler.release>`).
- **Apache Maven 3.9+** (`mvn` must be installed and added to `PATH`, since it was not found on PATH during environment inspection).
- **MySQL Server 8.0** (installed at `C:\Program Files\MySQL\MySQL Server 8.0`).
- **Node.js 18+ & npm** (for React/Vite dev & build tooling only).

---

## 4. MySQL Setup (Windows PowerShell)

```powershell
# 1. Start MySQL service (if not already running)
Start-Service MySQL80

# 2. Import schema and verified base data
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p < .\BMSathi-main\database\01_schema.sql
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p < .\BMSathi-main\database\02_seed_base.sql
# (If upgrading an existing MySQL database without recreating tables, run:)
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p < .\BMSathi-main\database\03_migration_additional_uploads.sql
```

---

## 5. Run the Java Spring Boot Backend (Windows PowerShell)

```powershell
cd BMSathi-main\bmsathi-backend

# Set required environment variables (replace with your own values)
$env:DB_HOST="localhost"
$env:DB_PORT="3306"
$env:DB_NAME="bmsathi"
$env:DB_USER="root"
$env:DB_PASSWORD="YOUR_MYSQL_PASSWORD"
$env:JWT_SECRET="replace-with-a-random-secret-at-least-32-chars"
$env:ADMIN_INVITE_CODE="your-chosen-admin-invite-code"
$env:GEMINI_API_KEY=""   # Optional: paste your Google Gemini API key to enable live AI mode

# Compile and start Spring Boot on http://localhost:5000
mvn clean spring-boot:run
```

On first startup with empty tables (`BMSATHI_AUTO_IMPORT=true`), `StartupDataInitializer` automatically imports:
- `Calendar.xlsx` → `academic_events` & `public_holidays`
- `Clubs.xlsx` → `clubs`
- `Courses.xlsx` → `subjects`, `elective_options`, `specializations`
- `Scholarships.xlsx` → `scholarships`, `scholarship_eligibility`, `scholarship_documents`
- `faculty_with_schedule.json` + `faculty_emails.json` → `faculty`, `faculty_cabins`, `timetables`
- `fire-escape-plan.html` geometry → `campus_blocks`, `campus_floors`, `campus_rooms` (PJ Block)
- **`server/data/additional_uploads/`** (scanned safely on startup & via Admin import, skipping duplicates and never overwriting valid data):
  - `Academic_Calendars_2026-27_New_Workbook.xlsx` → **28 new `VII Semester` events** (skips 59 `III & V` / `I Sem` duplicates)
  - `BMSCE_Clubs_Cleaned.xlsx` → **1 new club (`Gradient Student Club`)** + blank `priority` / `review_notes` enrichment without overwriting valid Instagram links
  - `staff_directory_cleaned.xlsx` → fills **21 missing faculty `cabin_number` fields** (`5th FL`, `Tutorial 1`)
  - `cse department all the faculty timetable.pdf` → Apache PDFBox parses 193 pages, adds **`Prof. Harsha Matadhikari [HSM]`**, fills **7 missing departments/codes**, flags blank-header template pages `[127, 170, 181, 182]`
  - `Public_Holidays_2027.xlsx`, duplicate `Courses.xlsx` (SHA-256 identical), and older `fire-escape-plan.html` → detected & skipped safely

Admins can re-run imports or upload new `.xlsx` / `.pdf` files anytime from **Admin Console → Excel Import** (or drop them into `server/data/additional_uploads/`). See [EXCEL_IMPORT_REPORT.md](documentation/EXCEL_IMPORT_REPORT.md) for the complete verified audit table.

---

## 6. Run the React Frontend (Windows PowerShell)

Open a second PowerShell terminal:

```powershell
cd BMSathi-main\client
npm install
npm run dev
```

Open `http://localhost:5174`. Vite proxies all `/api/*` calls directly to `http://localhost:5000`.

To build for production:
```powershell
npm run build
```

---

## 7. Quick Verification Checklist

1. `GET http://localhost:5000/api/health` → `{ "success": true, "database": "connected" }`
2. `GET http://localhost:5000/api/courses`, `/api/faculty`, `/api/navigation`, `/api/scholarships`, `/api/clubs`
3. Register a Student account (`@bmsce.ac.in`) and verify `/profile` edit persists after refresh.
4. Confirm student receives HTTP `403` on `/api/admin/stats`.
5. Register an Admin account using your `ADMIN_INVITE_CODE`, add a Notice / Room / Course in `/admin`, and confirm it immediately appears on the public page.
6. Test `/map`: switch between PJ Block (8 levels) and PG Block (5 levels), search a room, click a room.
7. Test `/sathi`: verify Demo Mode badge appears without `GEMINI_API_KEY`, or live Gemini response with `GEMINI_API_KEY`.

---

## 8. Strict Stack Compliance & Limitations

- **NO** JPA / Hibernate (pure `JdbcTemplate` with parameterized SQL).
- **NO** MongoDB or Node/Express used as the application backend.
- **PG Block** official wall plans were not included in the workspace documents, so PG Block floors are honestly shown as schematic placeholders with zero fabricated rooms.
- **Campus facilities** whose exact locations were not in the supplied documents (`Main Campus Canteen`, `Cafeteria`, `Sports Ground`, `Stationery Shop`) are marked `Pending verification` until updated by an Admin.
- **Gemini AI** runs in clearly labelled **Demo Mode** (verified MySQL lookup) whenever `GEMINI_API_KEY` is not set.
