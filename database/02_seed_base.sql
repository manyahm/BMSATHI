-- =====================================================================
-- BMSathi Base Reference Data (Verified structural rows only)
-- Detailed Excel/JSON records are imported via Java Apache POI + JDBC.
-- =====================================================================

USE bmsathi;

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
  ('Auditorium 1 (Seminar Hall, cap. 284)', 'Auditorium', 'PJ Block · Ground Floor', 'Main ground-floor seminar hall / auditorium from wall plan.', 'Schematic (wall plan)'),
  ('Auditorium 2 (Seminar Hall, cap. 178)', 'Auditorium', 'PJ Block · Ground Floor', 'Secondary ground-floor seminar hall / auditorium from wall plan.', 'Schematic (wall plan)'),
  ('Central / PJ Block Library', 'Library', 'PJ Block · First Floor', 'Book bank, reading hall (88), digital library (116), periodicals, and study areas.', 'Schematic (wall plan)'),
  ('Accounts Section', 'Administration', 'PJ Block · Ground Floor', 'Accounts section shown on PJ Block Ground Floor wall plan.', 'Schematic (wall plan)'),
  ('Dining Area', 'Canteen / Dining', 'PJ Block · Ground Floor', 'Dining area marked on PJ Block Ground Floor wall plan.', 'Schematic (wall plan)'),
  ('Washrooms (Gents & Ladies)', 'Washrooms', 'PJ Block · All Floors (Ground–7th)', 'Multiple washroom bays marked across PJ Block floor plans.', 'Schematic (wall plan)'),
  ('Faculty & Staff Areas', 'Staff Areas', 'PJ Block · Floors 2–7', 'Department staff rooms, HOD cabins, and research scholar rooms.', 'Schematic (wall plan)'),
  ('Seminar Halls (Upper Floors)', 'Seminar Hall', 'PJ Block · 3rd, 4th, 5th, 6th, 7th Floors', 'Seminar halls listed on upper PJ Block floors (cap. 100–150).', 'Schematic (wall plan)'),
  ('Main Campus Canteen', 'Canteen', 'Location pending verification', 'Add verified building/floor details via Admin Console.', 'Pending verification'),
  ('Cafeteria', 'Cafeteria', 'Location pending verification', 'Add verified building/floor details via Admin Console.', 'Pending verification'),
  ('Sports Ground', 'Ground', 'Location pending verification', 'Add verified location details via Admin Console.', 'Pending verification'),
  ('Stationery Shop', 'Stationery', 'Location pending verification', 'Add verified location details via Admin Console.', 'Pending verification')
ON DUPLICATE KEY UPDATE
  category = VALUES(category),
  location_text = VALUES(location_text),
  description = VALUES(description),
  verification_status = VALUES(verification_status);

-- PG Block 5 Floors (Schematic placeholders — NO fabricated rooms!)
INSERT INTO campus_floors (block_id, floor_key, floor_number, floor_name, department_summary, mode, view_box, is_schematic, plan_note)
SELECT b.id, f.floor_key, f.floor_number, f.floor_name, f.dept, 'empty', '0 0 1000 420', TRUE,
       'Schematic placeholder: official PG Block floor plans were not provided in workspace documents. Add verified rooms via Admin → Campus Map.'
FROM campus_blocks b
CROSS JOIN (
  SELECT 'PG-Ground' AS floor_key, 0 AS floor_number, 'Ground Floor' AS floor_name, 'Verified room details pending — add via Admin' AS dept
  UNION ALL SELECT 'PG-First', 1, 'First Floor', 'Verified room details pending — add via Admin'
  UNION ALL SELECT 'PG-Second', 2, 'Second Floor', 'Verified room details pending — add via Admin'
  UNION ALL SELECT 'PG-Third', 3, 'Third Floor', 'Verified room details pending — add via Admin'
  UNION ALL SELECT 'PG-Fourth', 4, 'Fourth Floor', 'Verified room details pending — add via Admin'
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
