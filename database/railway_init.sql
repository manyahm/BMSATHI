-- =====================================================================
-- BMSathi Railway / Generic MySQL Initialization Script
-- Combined from 01_schema.sql + 02_seed_base.sql WITHOUT hardcoded
-- CREATE DATABASE / USE bmsathi statements, so it runs safely inside
-- Railway's default database (usually named ailway) or any database
-- you select. Safe & idempotent: uses CREATE TABLE IF NOT EXISTS and
-- duplicate-safe inserts. Never drops tables or deletes records.
-- =====================================================================

-- =====================================================================
-- BMSathi College Portal - MySQL 8.0 Relational Schema
-- Stack: React + Vite -> Java Spring Boot + JDBC (JdbcTemplate) -> MySQL
-- Strictly NO JPA / Hibernate. Run via MySQL CLI or Workbench.
-- =====================================================================

SET FOREIGN_KEY_CHECKS = 0;

-- 1. Roles
CREATE TABLE IF NOT EXISTS roles (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(32) NOT NULL UNIQUE,
  description VARCHAR(255) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Departments
CREATE TABLE IF NOT EXISTS departments (
  id INT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(20) NOT NULL UNIQUE,
  name VARCHAR(150) NOT NULL UNIQUE,
  description VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Users
CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  email VARCHAR(190) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role_id INT NOT NULL,
  department_id INT NULL,
  department_name VARCHAR(150) NULL,
  semester TINYINT NULL,
  usn VARCHAR(30) NULL,
  bio VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id),
  CONSTRAINT fk_users_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE SET NULL,
  CONSTRAINT chk_users_semester CHECK (semester IS NULL OR (semester >= 1 AND semester <= 8)),
  INDEX idx_users_role (role_id),
  INDEX idx_users_dept (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Campus Blocks
CREATE TABLE IF NOT EXISTS campus_blocks (
  id INT AUTO_INCREMENT PRIMARY KEY,
  block_key VARCHAR(40) NOT NULL UNIQUE,
  block_name VARCHAR(150) NOT NULL,
  address VARCHAR(255) NOT NULL DEFAULT 'BMS College of Engineering, Bull Temple Road, Basavanagudi, Bengaluru 560019',
  total_floors INT NOT NULL,
  is_schematic BOOLEAN NOT NULL DEFAULT TRUE,
  plan_source VARCHAR(255) NULL,
  description VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Campus Floors
CREATE TABLE IF NOT EXISTS campus_floors (
  id INT AUTO_INCREMENT PRIMARY KEY,
  block_id INT NOT NULL,
  floor_key VARCHAR(40) NOT NULL,
  floor_number INT NOT NULL,
  floor_name VARCHAR(100) NOT NULL,
  department_summary VARCHAR(255) NULL,
  mode VARCHAR(20) NOT NULL DEFAULT 'grid',
  view_box VARCHAR(40) NOT NULL DEFAULT '0 0 1000 640',
  clip_outline BOOLEAN NOT NULL DEFAULT FALSE,
  outline_path TEXT NULL,
  corridors_json TEXT NULL,
  stairs_json TEXT NULL,
  extra_labels_json TEXT NULL,
  layout_version VARCHAR(60) NULL,
  is_schematic BOOLEAN NOT NULL DEFAULT TRUE,
  plan_note VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_floors_block FOREIGN KEY (block_id) REFERENCES campus_blocks(id) ON DELETE CASCADE,
  UNIQUE KEY uq_block_floor_key (block_id, floor_key),
  INDEX idx_floors_block_num (block_id, floor_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Campus Rooms
CREATE TABLE IF NOT EXISTS campus_rooms (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  floor_id INT NOT NULL,
  room_code VARCHAR(80) NOT NULL,
  room_no VARCHAR(80) NULL,
  label VARCHAR(200) NOT NULL,
  room_type VARCHAR(30) NOT NULL DEFAULT 'class',
  kind VARCHAR(10) NULL,
  x INT NOT NULL DEFAULT 40,
  y INT NOT NULL DEFAULT 40,
  width INT NOT NULL DEFAULT 120,
  height INT NOT NULL DEFAULT 70,
  interactive BOOLEAN NOT NULL DEFAULT TRUE,
  capacity INT NULL,
  details VARCHAR(500) NULL,
  verification_status VARCHAR(40) NOT NULL DEFAULT 'Schematic',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_rooms_floor FOREIGN KEY (floor_id) REFERENCES campus_floors(id) ON DELETE CASCADE,
  UNIQUE KEY uq_floor_room_code (floor_id, room_code),
  INDEX idx_rooms_label (label),
  INDEX idx_rooms_type (room_type),
  INDEX idx_rooms_no (room_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Campus Facilities
CREATE TABLE IF NOT EXISTS campus_facilities (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(150) NOT NULL UNIQUE,
  category VARCHAR(80) NOT NULL,
  block_id INT NULL,
  floor_id INT NULL,
  room_id BIGINT NULL,
  location_text VARCHAR(255) NULL,
  description VARCHAR(500) NULL,
  verification_status VARCHAR(60) NOT NULL DEFAULT 'Pending verification',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_fac_block FOREIGN KEY (block_id) REFERENCES campus_blocks(id) ON DELETE SET NULL,
  CONSTRAINT fk_fac_floor FOREIGN KEY (floor_id) REFERENCES campus_floors(id) ON DELETE SET NULL,
  CONSTRAINT fk_fac_room FOREIGN KEY (room_id) REFERENCES campus_rooms(id) ON DELETE SET NULL,
  INDEX idx_facilities_cat (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Faculty
CREATE TABLE IF NOT EXISTS faculty (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  external_id INT NULL UNIQUE,
  title VARCHAR(30) NULL,
  name VARCHAR(180) NOT NULL,
  name_in_timetable VARCHAR(180) NULL,
  name_in_directory VARCHAR(180) NULL,
  short_code VARCHAR(30) NULL,
  designation VARCHAR(120) NULL,
  department_id INT NULL,
  department_name VARCHAR(150) NULL,
  email VARCHAR(190) NULL,
  mobile VARCHAR(40) NULL,
  directory_remarks VARCHAR(500) NULL,
  in_timetable BOOLEAN NOT NULL DEFAULT FALSE,
  in_directory BOOLEAN NOT NULL DEFAULT FALSE,
  match_type VARCHAR(80) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_faculty_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE SET NULL,
  INDEX idx_faculty_name (name),
  INDEX idx_faculty_dept (department_name),
  INDEX idx_faculty_short (short_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. Faculty Cabins
CREATE TABLE IF NOT EXISTS faculty_cabins (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  faculty_id BIGINT NOT NULL UNIQUE,
  block_id INT NULL,
  building_name VARCHAR(120) NULL,
  floor_number INT NULL,
  cabin_number VARCHAR(50) NULL,
  room_id BIGINT NULL,
  verification_status VARCHAR(40) NOT NULL DEFAULT 'Verified',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_cabins_faculty FOREIGN KEY (faculty_id) REFERENCES faculty(id) ON DELETE CASCADE,
  CONSTRAINT fk_cabins_block FOREIGN KEY (block_id) REFERENCES campus_blocks(id) ON DELETE SET NULL,
  CONSTRAINT fk_cabins_room FOREIGN KEY (room_id) REFERENCES campus_rooms(id) ON DELETE SET NULL,
  INDEX idx_cabins_building_floor (building_name, floor_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Timetables
CREATE TABLE IF NOT EXISTS timetables (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  faculty_id BIGINT NOT NULL,
  day_of_week VARCHAR(10) NOT NULL,
  start_period TINYINT NOT NULL,
  end_period TINYINT NOT NULL,
  start_time VARCHAR(16) NULL,
  end_time VARCHAR(16) NULL,
  periods_covered TINYINT NOT NULL DEFAULT 1,
  subject_section VARCHAR(180) NULL,
  is_lab BOOLEAN NOT NULL DEFAULT FALSE,
  room_no VARCHAR(50) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_tt_faculty FOREIGN KEY (faculty_id) REFERENCES faculty(id) ON DELETE CASCADE,
  INDEX idx_tt_faculty_day (faculty_id, day_of_week)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. Semesters
CREATE TABLE IF NOT EXISTS semesters (
  id INT AUTO_INCREMENT PRIMARY KEY,
  group_key VARCHAR(30) NOT NULL UNIQUE,
  group_name VARCHAR(60) NOT NULL,
  year_no TINYINT NULL,
  semester_no TINYINT NULL,
  cycle VARCHAR(10) NULL,
  frontend_tab VARCHAR(40) NULL,
  total_credits_printed DECIMAL(5,2) NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. Subjects (Courses)
CREATE TABLE IF NOT EXISTS subjects (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  semester_id INT NULL,
  group_key VARCHAR(30) NOT NULL,
  group_name VARCHAR(60) NOT NULL,
  year_no TINYINT NULL,
  semester_no TINYINT NULL,
  cycle VARCHAR(10) NULL,
  frontend_tab VARCHAR(40) NULL,
  sno INT NULL,
  slot_key VARCHAR(40) NULL,
  course_code VARCHAR(50) NULL,
  course_name VARCHAR(255) NOT NULL,
  note VARCHAR(500) NULL,
  credits DECIMAL(4,1) NOT NULL DEFAULT 0,
  category VARCHAR(40) NULL,
  course_type VARCHAR(30) NOT NULL DEFAULT 'core',
  non_credit BOOLEAN NOT NULL DEFAULT FALSE,
  lateral_entry_only BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_subjects_sem FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE SET NULL,
  INDEX idx_subjects_group (group_key),
  INDEX idx_subjects_sem (semester_no),
  INDEX idx_subjects_code (course_code),
  INDEX idx_subjects_slot (slot_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. Specializations
CREATE TABLE IF NOT EXISTS specializations (
  id INT AUTO_INCREMENT PRIMARY KEY,
  spec_key VARCHAR(20) NOT NULL UNIQUE,
  name VARCHAR(180) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 14. Elective Options
CREATE TABLE IF NOT EXISTS elective_options (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  slot_key VARCHAR(40) NOT NULL,
  group_key VARCHAR(30) NULL,
  elective_slot VARCHAR(150) NULL,
  selection_rule VARCHAR(150) NULL,
  option_no INT NULL,
  spec_key VARCHAR(20) NULL,
  specialization VARCHAR(180) NULL,
  option_code VARCHAR(50) NULL,
  option_name VARCHAR(255) NULL,
  remarks VARCHAR(255) NULL,
  INDEX idx_elective_slot (slot_key),
  INDEX idx_elective_group (group_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 15. Study Materials (Notes + PYQs)
CREATE TABLE IF NOT EXISTS study_materials (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(200) NOT NULL,
  description VARCHAR(600) NULL,
  url VARCHAR(500) NOT NULL,
  material_type VARCHAR(40) NOT NULL DEFAULT 'portal',
  subject_code VARCHAR(50) NULL,
  semester_no TINYINT NULL,
  sort_order INT NOT NULL DEFAULT 1,
  created_by BIGINT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_materials_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_materials_order (sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 16. Academic Events (Calendar events, CIE, SEE, college events)
CREATE TABLE IF NOT EXISTS academic_events (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(255) NOT NULL,
  event_type VARCHAR(30) NOT NULL DEFAULT 'event',
  raw_type VARCHAR(80) NOT NULL DEFAULT 'Academic Event',
  applies_to VARCHAR(120) NULL DEFAULT 'All',
  month_label VARCHAR(40) NULL,
  day_name VARCHAR(30) NULL,
  days_text VARCHAR(40) NULL,
  start_date DATE NULL,
  end_date DATE NULL,
  original_date_text VARCHAR(160) NULL,
  note VARCHAR(600) NULL,
  undated BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_events_start (start_date),
  INDEX idx_events_type (event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 17. Public Holidays
CREATE TABLE IF NOT EXISTS public_holidays (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(255) NOT NULL,
  holiday_date DATE NULL,
  end_date DATE NULL,
  day_name VARCHAR(30) NULL,
  month_label VARCHAR(40) NULL,
  days_text VARCHAR(40) NULL,
  applies_to VARCHAR(120) NULL DEFAULT 'All',
  original_date_text VARCHAR(160) NULL,
  note VARCHAR(600) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_holidays_date (holiday_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 18. Event Registrations
CREATE TABLE IF NOT EXISTS event_registrations (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'registered',
  registered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_evreg_event FOREIGN KEY (event_id) REFERENCES academic_events(id) ON DELETE CASCADE,
  CONSTRAINT fk_evreg_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  UNIQUE KEY uq_event_user (event_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 19. Scholarships
CREATE TABLE IF NOT EXISTS scholarships (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  sno INT NULL,
  name VARCHAR(255) NOT NULL,
  category VARCHAR(80) NOT NULL DEFAULT 'Government',
  scholarship_kind VARCHAR(30) NOT NULL DEFAULT 'government',
  provider VARCHAR(255) NULL,
  scholarship_type VARCHAR(150) NULL,
  amount VARCHAR(500) NULL,
  start_date_text VARCHAR(255) NULL,
  last_date_text VARCHAR(500) NULL,
  parsed_deadline DATE NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'check-portal',
  application_link VARCHAR(600) NULL,
  notification_link VARCHAR(600) NULL,
  renewal_available VARCHAR(150) NULL,
  priority_tier VARCHAR(120) NULL,
  scope VARCHAR(120) NULL,
  verification_status VARCHAR(500) NULL,
  verified_by VARCHAR(150) NULL,
  date_last_verified VARCHAR(80) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_sch_kind (scholarship_kind),
  INDEX idx_sch_status (status),
  INDEX idx_sch_deadline (parsed_deadline)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 20. Scholarship Eligibility
CREATE TABLE IF NOT EXISTS scholarship_eligibility (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  scholarship_id BIGINT NOT NULL UNIQUE,
  admission_type VARCHAR(150) NULL,
  eligible_student_category VARCHAR(500) NULL,
  gender_criteria VARCHAR(255) NULL,
  income_limit VARCHAR(255) NULL,
  other_criteria TEXT NULL,
  CONSTRAINT fk_schelig_sch FOREIGN KEY (scholarship_id) REFERENCES scholarships(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 21. Scholarship Documents
CREATE TABLE IF NOT EXISTS scholarship_documents (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  scholarship_id BIGINT NOT NULL,
  document_name VARCHAR(255) NOT NULL,
  CONSTRAINT fk_schdoc_sch FOREIGN KEY (scholarship_id) REFERENCES scholarships(id) ON DELETE CASCADE,
  INDEX idx_schdoc_sch (scholarship_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 22. Clubs
CREATE TABLE IF NOT EXISTS clubs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  sno INT NULL,
  name VARCHAR(180) NOT NULL UNIQUE,
  category VARCHAR(120) NOT NULL DEFAULT 'Student Club',
  description TEXT NULL,
  activities TEXT NULL,
  instagram_link VARCHAR(500) NULL,
  priority VARCHAR(40) NULL,
  review_notes VARCHAR(500) NULL,
  icon VARCHAR(40) NOT NULL DEFAULT 'users',
  status VARCHAR(30) NOT NULL DEFAULT 'active',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_clubs_cat (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 23. Club Coordinators
CREATE TABLE IF NOT EXISTS club_coordinators (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  club_id BIGINT NOT NULL,
  name VARCHAR(150) NOT NULL,
  role_title VARCHAR(100) NULL,
  email VARCHAR(190) NULL,
  phone VARCHAR(40) NULL,
  verification_status VARCHAR(60) NOT NULL DEFAULT 'Pending verification',
  CONSTRAINT fk_clubcoord_club FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 24. Club Members
CREATE TABLE IF NOT EXISTS club_members (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  club_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  membership_status VARCHAR(30) NOT NULL DEFAULT 'requested',
  message VARCHAR(400) NULL,
  joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_clubmem_club FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE,
  CONSTRAINT fk_clubmem_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  UNIQUE KEY uq_club_user (club_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 25. Club Announcements
CREATE TABLE IF NOT EXISTS club_announcements (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  club_id BIGINT NOT NULL,
  title VARCHAR(200) NOT NULL,
  content TEXT NOT NULL,
  event_date DATE NULL,
  created_by BIGINT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_clubann_club FOREIGN KEY (club_id) REFERENCES clubs(id) ON DELETE CASCADE,
  CONSTRAINT fk_clubann_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 26. Notices (Home Notice Board + Admin Announcements)
CREATE TABLE IF NOT EXISTS notices (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(255) NOT NULL,
  content TEXT NOT NULL,
  url VARCHAR(500) NULL,
  category VARCHAR(60) NOT NULL DEFAULT 'general',
  source_type VARCHAR(40) NOT NULL DEFAULT 'admin-note',
  author_email VARCHAR(190) NULL,
  created_by BIGINT NULL,
  is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_notices_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_notices_updated (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 27. Official Web Knowledge (synced bmsce.ac.in pages for Sathi AI RAG)
CREATE TABLE IF NOT EXISTS web_knowledge (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  url VARCHAR(500) NOT NULL UNIQUE,
  title VARCHAR(255) NOT NULL,
  content MEDIUMTEXT NOT NULL,
  source_type VARCHAR(40) NOT NULL DEFAULT 'official-web',
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 28. Chatbot Conversations
CREATE TABLE IF NOT EXISTS chatbot_conversations (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL,
  client_key VARCHAR(120) NULL,
  title VARCHAR(180) NOT NULL DEFAULT 'New conversation',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_chatconv_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_chatconv_user (user_id, updated_at),
  INDEX idx_chatconv_client (client_key, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 29. Chatbot Messages
CREATE TABLE IF NOT EXISTS chatbot_messages (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT NOT NULL,
  role VARCHAR(20) NOT NULL,
  content MEDIUMTEXT NOT NULL,
  links_json TEXT NULL,
  map_highlights_json TEXT NULL,
  sources_json TEXT NULL,
  provider_mode VARCHAR(60) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_chatmsg_conv FOREIGN KEY (conversation_id) REFERENCES chatbot_conversations(id) ON DELETE CASCADE,
  INDEX idx_chatmsg_conv (conversation_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 30. Excel / Document Import Audit Logs
CREATE TABLE IF NOT EXISTS import_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  file_name VARCHAR(255) NOT NULL,
  file_type VARCHAR(40) NOT NULL,
  records_found INT NOT NULL DEFAULT 0,
  records_imported INT NOT NULL DEFAULT 0,
  duplicates_skipped INT NOT NULL DEFAULT 0,
  invalid_records INT NOT NULL DEFAULT 0,
  needs_review INT NOT NULL DEFAULT 0,
  errors_text TEXT NULL,
  imported_by VARCHAR(190) NULL,
  imported_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;


-- =====================================================================
-- BMSathi Base Reference Data (Verified structural rows only)
-- Detailed Excel/JSON records are imported via Java Apache POI + JDBC.
-- =====================================================================

-- Roles
INSERT INTO roles (name, description) VALUES
  ('STUDENT', 'Standard BMSCE student account'),
  ('ADMIN', 'BMSathi portal administrator with content management access')
ON DUPLICATE KEY UPDATE description = VALUES(description);

-- Departments (core BMSCE departments referenced in source documents)
INSERT INTO departments (code, name, description) VALUES
  ('CSE', 'Computer Science & Engineering', 'Department of Computer Science & Engineering'),
  ('ISE', 'Information Science & Engineering', 'Department of Information Science & Engineering'),
  ('ECE', 'Electronics & Communication Engineering', 'Department of Electronics & Communication Engineering'),
  ('MEL', 'Machine Learning (AI & ML)', 'Department of Machine Learning / AI & ML'),
  ('CDS', 'Computer Science & Engineering (Data Science)', 'Department of CSE (Data Science)'),
  ('ADS', 'Artificial Intelligence & Data Science', 'Department of AI & Data Science'),
  ('CSI', 'Computer Science & Engineering (IoT & CS)', 'Department of CSE (IoT & Cyber Security)'),
  ('ME', 'Mechanical Engineering', 'Department of Mechanical Engineering'),
  ('CE', 'Civil Engineering', 'Department of Civil Engineering'),
  ('FY', 'First Year / Basic Sciences', 'Physics, Chemistry, Mathematics & Humanities')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- Campus Blocks
INSERT INTO campus_blocks (block_key, block_name, address, total_floors, is_schematic, plan_source, description) VALUES
  ('pj-block', 'PJ Block (Platinum Jubilee Block)', 'BMS College of Engineering, Bull Temple Road, Basavanagudi, Bengaluru 560019', 7, TRUE,
   'Redrawn schematic from supplied fire-escape-plan.html wall plans',
   'Ground Floor plus Floors 1 to 7 (8 levels total). Positions are approximate schematic representations.'),
  ('pg-block', 'PG Block', 'BMS College of Engineering, Bull Temple Road, Basavanagudi, Bengaluru 560019', 5, TRUE,
   'Official PG Block floor plans were not provided in source documents',
   '5 floors listed (Ground to 4th Floor). Schematic placeholder only; no classroom positions are fabricated. Admins can add verified rooms.')
ON DUPLICATE KEY UPDATE
  block_name = VALUES(block_name),
  total_floors = VALUES(total_floors),
  plan_source = VALUES(plan_source),
  description = VALUES(description);

-- Verified Campus Facilities directory (no fabricated locations!)
INSERT INTO campus_facilities (name, category, location_text, description, verification_status) VALUES
  ('Auditorium 1 (Seminar Hall, cap. 284)', 'Auditorium', 'PJ Block Â· Ground Floor', 'Main ground-floor seminar hall / auditorium from wall plan.', 'Schematic (wall plan)'),
  ('Auditorium 2 (Seminar Hall, cap. 178)', 'Auditorium', 'PJ Block Â· Ground Floor', 'Secondary ground-floor seminar hall / auditorium from wall plan.', 'Schematic (wall plan)'),
  ('Central / PJ Block Library', 'Library', 'PJ Block Â· First Floor', 'Book bank, reading hall (88), digital library (116), periodicals, and study areas.', 'Schematic (wall plan)'),
  ('Accounts Section', 'Administration', 'PJ Block Â· Ground Floor', 'Accounts section shown on PJ Block Ground Floor wall plan.', 'Schematic (wall plan)'),
  ('Dining Area', 'Canteen / Dining', 'PJ Block Â· Ground Floor', 'Dining area marked on PJ Block Ground Floor wall plan.', 'Schematic (wall plan)'),
  ('Washrooms (Gents & Ladies)', 'Washrooms', 'PJ Block Â· All Floors (Groundâ€“7th)', 'Multiple washroom bays marked across PJ Block floor plans.', 'Schematic (wall plan)'),
  ('Faculty & Staff Areas', 'Staff Areas', 'PJ Block Â· Floors 2â€“7', 'Department staff rooms, HOD cabins, and research scholar rooms.', 'Schematic (wall plan)'),
  ('Seminar Halls (Upper Floors)', 'Seminar Hall', 'PJ Block Â· 3rd, 4th, 5th, 6th, 7th Floors', 'Seminar halls listed on upper PJ Block floors (cap. 100â€“150).', 'Schematic (wall plan)'),
  ('Main Campus Canteen', 'Canteen', 'Location pending verification', 'Add verified building/floor details via Admin Console.', 'Pending verification'),
  ('Cafeteria', 'Cafeteria', 'Location pending verification', 'Add verified building/floor details via Admin Console.', 'Pending verification'),
  ('Sports Ground', 'Ground', 'Location pending verification', 'Add verified location details via Admin Console.', 'Pending verification'),
  ('Stationery Shop', 'Stationery', 'Location pending verification', 'Add verified location details via Admin Console.', 'Pending verification')
ON DUPLICATE KEY UPDATE
  category = VALUES(category),
  location_text = VALUES(location_text),
  description = VALUES(description),
  verification_status = VALUES(verification_status);

-- PG Block 5 Floors (Schematic placeholders â€” NO fabricated rooms!)
INSERT INTO campus_floors (block_id, floor_key, floor_number, floor_name, department_summary, mode, view_box, is_schematic, plan_note)
SELECT b.id, f.floor_key, f.floor_number, f.floor_name, f.dept, 'empty', '0 0 1000 420', TRUE,
       'Schematic placeholder: official PG Block floor plans were not provided in workspace documents. Add verified rooms via Admin â†’ Campus Map.'
FROM campus_blocks b
CROSS JOIN (
  SELECT 'PG-Ground' AS floor_key, 0 AS floor_number, 'Ground Floor' AS floor_name, 'Verified room details pending â€” add via Admin' AS dept
  UNION ALL SELECT 'PG-First', 1, 'First Floor', 'Verified room details pending â€” add via Admin'
  UNION ALL SELECT 'PG-Second', 2, 'Second Floor', 'Verified room details pending â€” add via Admin'
  UNION ALL SELECT 'PG-Third', 3, 'Third Floor', 'Verified room details pending â€” add via Admin'
  UNION ALL SELECT 'PG-Fourth', 4, 'Fourth Floor', 'Verified room details pending â€” add via Admin'
) f
WHERE b.block_key = 'pg-block'
ON DUPLICATE KEY UPDATE
  floor_name = VALUES(floor_name),
  plan_note = VALUES(plan_note);

-- Semesters reference rows
INSERT INTO semesters (group_key, group_name, year_no, semester_no, cycle, frontend_tab) VALUES
  ('c-cycle', 'C-Cycle', 1, NULL, 'C', 'Sem 1&2'),
  ('p-cycle', 'P-Cycle', 1, NULL, 'P', 'Sem 1&2'),
  ('sem-3', 'Semester 3', 2, 3, NULL, 'Sem 3'),
  ('sem-4', 'Semester 4', 2, 4, NULL, 'Sem 4'),
  ('sem-5', 'Semester 5', 3, 5, NULL, 'Sem 5'),
  ('sem-6', 'Semester 6', 3, 6, NULL, 'Sem 6'),
  ('sem-7', 'Semester 7', 4, 7, NULL, 'Sem 7'),
  ('sem-8', 'Semester 8', 4, 8, NULL, 'Sem 8')
ON DUPLICATE KEY UPDATE group_name = VALUES(group_name);

-- Default study material portals (preserved from original dataBuilders.js)
INSERT INTO study_materials (title, description, url, material_type, sort_order)
SELECT * FROM (
  SELECT 'BMSCE Official Syllabus & Scheme' AS title,
         'Official BMS College of Engineering curriculum, scheme, and syllabus archive.' AS description,
         'https://bmsce.ac.in/home/Syllabus' AS url,
         'syllabus' AS material_type,
         1 AS sort_order
  UNION ALL
  SELECT 'SkipXam',
         'Previous year question papers, solved notes, and quick exam revision material.',
         'https://skipxam.com',
         'pyq',
         2
  UNION ALL
  SELECT 'NoteGo',
         'Student-shared handwritten and typed notes organised by subject (update URL via Admin if changed).',
         '#',
         'notes',
         3
) tmp
WHERE NOT EXISTS (SELECT 1 FROM study_materials LIMIT 1);
