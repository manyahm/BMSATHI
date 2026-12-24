# BMSathi — API Documentation (Java Spring Boot + JDBC + MySQL)

Base URL (local dev): `http://localhost:5000`  
Vite dev proxy forwards `/api/*` → `http://localhost:5000`.

Auth header for protected endpoints:  
`Authorization: Bearer <jwt_token>`

## Health
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/` | Public | Service banner |
| GET | `/api/test` | Public | Quick ping |
| GET | `/api/health` | Public | Live MySQL `SELECT 1` status |

## Authentication & Profile
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Public | Register `@bmsce.ac.in` account (BCrypt password hash) |
| POST | `/api/auth/login` | Public | Login & receive signed JWT |
| GET | `/api/auth/me` | Auth | Current user profile |
| PATCH | `/api/auth/me` | Auth | Edit name, department, semester, USN, bio |
| GET | `/api/auth/users` | Admin | List all users |
| PATCH | `/api/auth/users/:id/role` | Admin | Change user role (`student` / `admin`) |
| DELETE | `/api/auth/users/:id` | Admin | Delete another user |

## Academics, Calendar & Study Materials
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/api/departments` | Public | Departments list |
| POST/PUT/DELETE | `/api/departments[/:id]` | Admin | Manage departments |
| GET | `/api/semesters` | Public | Semester / cycle reference rows |
| GET | `/api/courses` (`/api/subjects`) | Public | Subjects + elective options + specializations |
| POST/PUT/DELETE | `/api/courses[/:id]` | Admin | Manage subjects |
| GET | `/api/notes` (`/api/study-materials`) | Public | Study material & PYQ links |
| POST/PUT/DELETE | `/api/notes[/:id]` | Admin | Manage study materials |
| GET | `/api/calendar` | Public | Combined academic events + public holidays |
| GET | `/api/events` | Public | Academic events only |
| GET | `/api/holidays` | Public | Public holidays only |
| POST/PUT/DELETE | `/api/calendar[/:id]` | Admin | Manage events / holidays |
| GET | `/api/events/my-registrations` | Auth | Logged-in user's event registrations |
| POST/DELETE | `/api/events/:id/register` | Auth | Register / unregister for an academic event |

## Faculty Directory & Timetables
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/api/faculty` | Public | Faculty list with cabin info & weekly schedules |
| GET | `/api/faculty/search?q=` | Public | Search faculty by name, code, dept, cabin, email |
| GET | `/api/faculty/:id/timetable` | Public | Single faculty weekly schedule |
| POST/PUT/DELETE | `/api/faculty[/:id]` | Admin | Manage faculty & cabin info |

## Interactive Campus Map (PJ Block & PG Block)
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/api/navigation` | Public | All blocks, floors, rooms & facilities |
| GET | `/api/navigation/blocks` | Public | Campus blocks (`pj-block`, `pg-block`) |
| GET | `/api/navigation/facilities` | Public | Campus facilities directory |
| GET | `/api/navigation/search?q=` | Public | Search rooms, facilities & faculty cabins |
| GET | `/api/navigation/:floorKey` | Public | Single floor plan & rooms |
| POST | `/api/navigation/:floorKey/rooms` | Admin | Add room to any PJ/PG floor |
| PUT/DELETE | `/api/navigation/:floorKey/rooms/:roomId` | Admin | Edit/delete room |

## Scholarships & Clubs
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/api/scholarships` | Public | Scholarships + eligibility + required documents |
| POST/PUT/DELETE | `/api/scholarships[/:id]` | Admin | Manage scholarships |
| GET | `/api/clubs` | Public | Clubs + coordinators + announcements + member counts |
| GET | `/api/clubs/my-memberships` | Auth | Logged-in user's club join requests |
| POST/DELETE | `/api/clubs/:id/join` | Auth | Request to join / withdraw from a club |
| POST | `/api/clubs/:id/announcements` | Admin | Add club announcement |
| POST/PUT/DELETE | `/api/clubs[/:id]` | Admin | Manage clubs |

## Notices, Knowledge Base & Excel Import
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/api/notices` | Public | Home Notice Board announcements |
| POST/DELETE | `/api/notices[/:id]` | Admin | Publish / delete notice |
| GET | `/api/knowledge` | Admin | View indexed `bmsce.ac.in` pages & notices |
| POST | `/api/knowledge/sync` | Admin | Sync official `bmsce.ac.in` pages (Jsoup) |
| POST/DELETE | `/api/knowledge/note` / `/api/knowledge/:id` | Admin | Add / remove notice |
| GET | `/api/admin/stats` | Admin | MySQL row counts + Gemini configuration flag |
| POST | `/api/admin/import` | Admin | Run Apache POI + PDFBox importer over `server/data/` and `server/data/additional_uploads/` (skips duplicates, fills only missing fields) |
| POST | `/api/admin/upload-excel` | Admin | Upload future `.xlsx` or `.pdf` (`multipart/form-data`, `targetType`: `auto`, `courses`, `calendar`, `holidays`, `scholarships`, `clubs`, `staff`) |
| POST | `/api/admin/upload-pdf` | Admin | Upload future `.pdf` (parses faculty timetable PDFs via Apache PDFBox 3.0.3 or flags scanned PDFs for OCR review) |
| GET | `/api/admin/import-logs` | Admin | Audit trail of Excel/JSON/PDF imports |
| POST/DELETE | `/api/admin/facilities[/:id]` | Admin | Manage campus facilities |

## Sathi AI (Google Gemini via Java Backend)
| Method | Endpoint | Auth | Purpose |
| --- | --- | --- | --- |
| GET | `/api/chat/status` | Public | Returns `{ geminiConfigured, mode }` |
| POST | `/api/chat` | Auth | Send question, retrieve MySQL context, call Gemini (or Demo Mode), store history |
| GET | `/api/chat/sessions` | Auth | List user's conversations |
| GET/DELETE | `/api/chat/sessions/:id` | Auth | Fetch / delete conversation |
