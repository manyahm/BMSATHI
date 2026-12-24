package in.ac.bmsce.bmsathi.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class FacultyRepository {

    private final JdbcTemplate jdbc;

    public FacultyRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countAll() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM faculty", Integer.class);
        return n == null ? 0 : n;
    }

    public List<Map<String, Object>> findAllWithSchedule() {
        List<Map<String, Object>> list = jdbc.query(
                """
                SELECT f.id, f.external_id, f.title, f.name, f.name_in_timetable, f.name_in_directory,
                       f.short_code, f.designation, f.department_name, f.email, f.mobile,
                       f.directory_remarks, f.in_timetable, f.in_directory, f.match_type,
                       c.building_name, c.floor_number, c.cabin_number
                FROM faculty f
                LEFT JOIN faculty_cabins c ON c.faculty_id = f.id
                ORDER BY f.name ASC, f.id ASC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    long id = rs.getLong("id");
                    int ext = rs.getInt("external_id");
                    m.put("id", id);
                    m.put("_id", rs.wasNull() ? id : ext);
                    m.put("dbId", id);
                    m.put("title", nullToEmpty(rs.getString("title")));
                    m.put("name", rs.getString("name"));
                    m.put("name_in_timetable", nullToEmpty(rs.getString("name_in_timetable")));
                    m.put("name_in_directory", nullToEmpty(rs.getString("name_in_directory")));
                    m.put("short_code", nullToEmpty(rs.getString("short_code")));
                    m.put("designation", nullToEmpty(rs.getString("designation")));
                    m.put("department", nullToEmpty(rs.getString("department_name")));
                    m.put("email", nullToEmpty(rs.getString("email")));
                    m.put("mobile", nullToEmpty(rs.getString("mobile")));
                    m.put("directory_remarks", nullToEmpty(rs.getString("directory_remarks")));
                    m.put("building", nullToEmpty(rs.getString("building_name")));
                    int fl = rs.getInt("floor_number");
                    m.put("floor", rs.wasNull() ? null : fl);
                    m.put("cabin", nullToEmpty(rs.getString("cabin_number")));
                    m.put("in_timetable", rs.getBoolean("in_timetable"));
                    m.put("in_directory", rs.getBoolean("in_directory"));
                    m.put("match_type", nullToEmpty(rs.getString("match_type")));
                    m.put("schedule", new ArrayList<Map<String, Object>>());
                    return m;
                }
        );

        Map<Long, List<Map<String, Object>>> schedules = loadAllSchedules();
        for (Map<String, Object> f : list) {
            long dbId = (Long) f.get("dbId");
            f.put("schedule", schedules.getOrDefault(dbId, List.of()));
        }
        return list;
    }

    public Optional<Map<String, Object>> findByIdOrExternal(long id) {
        return findAllWithSchedule().stream()
                .filter(f -> ((Number) f.get("id")).longValue() == id || ((Number) f.get("_id")).longValue() == id)
                .findFirst();
    }

    public List<Map<String, Object>> search(String q) {
        String term = q == null ? "" : q.trim().toLowerCase();
        if (term.isEmpty()) return List.of();
        return findAllWithSchedule().stream()
                .filter(f -> (f.get("name") + " " + f.get("name_in_timetable") + " " +
                        f.get("name_in_directory") + " " + f.get("short_code") + " " +
                        f.get("department") + " " + f.get("cabin") + " " + f.get("email"))
                        .toLowerCase().contains(term))
                .limit(25)
                .toList();
    }

    public boolean existsByExternalIdOrName(Integer externalId, String name) {
        if (externalId != null) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM faculty WHERE external_id = ?", Integer.class, externalId);
            if (n != null && n > 0) return true;
        }
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM faculty WHERE LOWER(name) = LOWER(?)", Integer.class, name);
        return n != null && n > 0;
    }

    /**
     * Finds an existing faculty DB id by non-generic short code or normalized name
     * (strips Dr./Prof./Mr./Ms./Mrs., bracketed codes, and non-alpha characters).
     */
    public Long findFacultyIdForMerge(String shortCode, String name) {
        String code = shortCode == null ? "" : shortCode.trim().toUpperCase();
        boolean usableCode = !code.isEmpty() && !java.util.Set.of("CSDS", "AIML", "CV", "EEE", "MCA", "AIDS", "CSE", "ISE", "ECE").contains(code);
        if (usableCode) {
            List<Long> ids = jdbc.query(
                    "SELECT id FROM faculty WHERE UPPER(TRIM(COALESCE(short_code,''))) = ? LIMIT 1",
                    (rs, rn) -> rs.getLong("id"),
                    code
            );
            if (!ids.isEmpty()) return ids.get(0);
        }
        String target = normalizeFacultyName(name);
        if (target.isEmpty()) return null;

        List<Map<String, Object>> rows = jdbc.query(
                "SELECT id, name, name_in_timetable, name_in_directory FROM faculty",
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("name", rs.getString("name"));
                    m.put("nt", rs.getString("name_in_timetable"));
                    m.put("nd", rs.getString("name_in_directory"));
                    return m;
                }
        );
        for (Map<String, Object> r : rows) {
            if (target.equals(normalizeFacultyName((String) r.get("name")))
                    || target.equals(normalizeFacultyName((String) r.get("nt")))
                    || target.equals(normalizeFacultyName((String) r.get("nd")))) {
                return (Long) r.get("id");
            }
        }
        return null;
    }

    /**
     * Strictly fills ONLY NULL/blank fields on an existing faculty record and its cabin row.
     * Returns true if at least one missing field was filled. NEVER overwrites valid data.
     */
    public boolean enrichMissingFields(long facultyId, String shortCode, String designation,
                                       String department, String mobile, String building,
                                       Integer floor, String cabin, String remarks) {
        String sc = blankNull(shortCode);
        String desig = blankNull(designation);
        String dept = blankNull(department);
        String mob = blankNull(mobile);
        String rem = blankNull(remarks);

        int updated = jdbc.update(
                """
                UPDATE faculty
                SET short_code = CASE WHEN (short_code IS NULL OR TRIM(short_code) = '') AND ? IS NOT NULL THEN ? ELSE short_code END,
                    designation = CASE WHEN (designation IS NULL OR TRIM(designation) = '') AND ? IS NOT NULL THEN ? ELSE designation END,
                    department_name = CASE WHEN (department_name IS NULL OR TRIM(department_name) = '') AND ? IS NOT NULL THEN ? ELSE department_name END,
                    mobile = CASE WHEN (mobile IS NULL OR TRIM(mobile) = '') AND ? IS NOT NULL THEN ? ELSE mobile END,
                    directory_remarks = CASE WHEN (directory_remarks IS NULL OR TRIM(directory_remarks) = '') AND ? IS NOT NULL THEN ? ELSE directory_remarks END
                WHERE id = ?
                  AND (
                    ((short_code IS NULL OR TRIM(short_code) = '') AND ? IS NOT NULL)
                    OR ((designation IS NULL OR TRIM(designation) = '') AND ? IS NOT NULL)
                    OR ((department_name IS NULL OR TRIM(department_name) = '') AND ? IS NOT NULL)
                    OR ((mobile IS NULL OR TRIM(mobile) = '') AND ? IS NOT NULL)
                    OR ((directory_remarks IS NULL OR TRIM(directory_remarks) = '') AND ? IS NOT NULL)
                  )
                """,
                sc, sc, desig, desig, dept, dept, mob, mob, rem, rem, facultyId,
                sc, desig, dept, mob, rem
        );

        String bld = blankNull(building);
        String cab = blankNull(cabin);
        boolean cabinUpdated = false;
        if (bld != null || floor != null || cab != null) {
            Integer existingCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM faculty_cabins WHERE faculty_id = ?",
                    Integer.class, facultyId
            );
            if (existingCount == null || existingCount == 0) {
                upsertCabin(facultyId, bld, floor, cab);
                cabinUpdated = true;
            } else {
                int cu = jdbc.update(
                        """
                        UPDATE faculty_cabins
                        SET building_name = CASE WHEN (building_name IS NULL OR TRIM(building_name) = '') AND ? IS NOT NULL THEN ? ELSE building_name END,
                            floor_number = CASE WHEN floor_number IS NULL AND ? IS NOT NULL THEN ? ELSE floor_number END,
                            cabin_number = CASE WHEN (cabin_number IS NULL OR TRIM(cabin_number) = '') AND ? IS NOT NULL THEN ? ELSE cabin_number END
                        WHERE faculty_id = ?
                          AND (
                            ((building_name IS NULL OR TRIM(building_name) = '') AND ? IS NOT NULL)
                            OR (floor_number IS NULL AND ? IS NOT NULL)
                            OR ((cabin_number IS NULL OR TRIM(cabin_number) = '') AND ? IS NOT NULL)
                          )
                        """,
                        bld, bld, floor, floor, cab, cab, facultyId,
                        bld, floor, cab
                );
                cabinUpdated = cu > 0;
            }
        }
        return updated > 0 || cabinUpdated;
    }

    public static String normalizeFacultyName(String s) {
        if (s == null) return "";
        String cleaned = s.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[\\(\\[].*?[\\)\\]]", " ")
                .trim();
        // Strip leading academic/honorific titles ONLY at the start of the string (never strip initials like "Dr. MR")
        cleaned = cleaned.replaceFirst("^(dr|prof|mr|ms|mrs)\\.?\\s+", "").trim();
        // Strip trailing department tags like "MCA", "CSDS", "AIML", "CSE" when another name precedes them
        cleaned = cleaned.replaceFirst("\\s+(mca|csds|aiml|aids|cse|ise|ece|eee|cv)\\s*$", "").trim();
        return cleaned.replaceAll("[^a-z]", "");
    }

    public long insertFaculty(Map<String, Object> p) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO faculty (external_id, title, name, name_in_timetable, name_in_directory,
                        short_code, designation, department_name, email, mobile, directory_remarks,
                        in_timetable, in_directory, match_type)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            Integer extId = toInt(p.get("externalId"));
            if (extId != null) ps.setInt(1, extId); else ps.setNull(1, Types.INTEGER);
            ps.setString(2, blankNull(p.get("title")));
            ps.setString(3, str(p, "name", "Unnamed Faculty"));
            ps.setString(4, blankNull(p.get("name_in_timetable")));
            ps.setString(5, blankNull(p.get("name_in_directory")));
            ps.setString(6, blankNull(p.get("short_code")));
            ps.setString(7, blankNull(p.get("designation")));
            ps.setString(8, blankNull(p.get("department")));
            ps.setString(9, blankNull(p.get("email")));
            ps.setString(10, blankNull(p.get("mobile")));
            ps.setString(11, blankNull(p.get("directory_remarks")));
            ps.setBoolean(12, Boolean.TRUE.equals(p.get("in_timetable")));
            ps.setBoolean(13, Boolean.TRUE.equals(p.get("in_directory")));
            ps.setString(14, blankNull(p.get("match_type")));
            return ps;
        }, kh);
        long facultyId = kh.getKey() != null ? kh.getKey().longValue() : -1L;
        if (facultyId > 0) {
            upsertCabin(facultyId, blankNull(p.get("building")), toInt(p.get("floor")), blankNull(p.get("cabin")));
        }
        return facultyId;
    }

    public int updateFaculty(long idOrExternal, Map<String, Object> p) {
        Long dbId = resolveDbId(idOrExternal);
        if (dbId == null) return 0;
        int updated = jdbc.update(
                """
                UPDATE faculty
                SET name=?, short_code=?, designation=?, department_name=?, email=?, mobile=?, directory_remarks=?
                WHERE id=?
                """,
                str(p, "name", ""), blankNull(p.get("short_code")), blankNull(p.get("designation")),
                blankNull(p.get("department")), blankNull(p.get("email")), blankNull(p.get("mobile")),
                blankNull(p.get("directory_remarks")), dbId
        );
        upsertCabin(dbId, blankNull(p.get("building")), toInt(p.get("floor")), blankNull(p.get("cabin")));
        return updated;
    }

    public int deleteFaculty(long idOrExternal) {
        Long dbId = resolveDbId(idOrExternal);
        if (dbId == null) return 0;
        return jdbc.update("DELETE FROM faculty WHERE id = ?", dbId);
    }

    public void upsertCabin(long facultyId, String building, Integer floor, String cabin) {
        if (building == null && floor == null && cabin == null) return;
        Integer blockId = null;
        if (building != null && building.toLowerCase().contains("pj")) {
            List<Integer> ids = jdbc.query("SELECT id FROM campus_blocks WHERE block_key='pj-block' LIMIT 1",
                    (rs, rn) -> rs.getInt("id"));
            if (!ids.isEmpty()) blockId = ids.get(0);
        } else if (building != null && building.toLowerCase().contains("pg")) {
            List<Integer> ids = jdbc.query("SELECT id FROM campus_blocks WHERE block_key='pg-block' LIMIT 1",
                    (rs, rn) -> rs.getInt("id"));
            if (!ids.isEmpty()) blockId = ids.get(0);
        }
        jdbc.update(
                """
                INSERT INTO faculty_cabins (faculty_id, block_id, building_name, floor_number, cabin_number)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  block_id = VALUES(block_id),
                  building_name = VALUES(building_name),
                  floor_number = VALUES(floor_number),
                  cabin_number = VALUES(cabin_number)
                """,
                facultyId, blockId, building, floor, cabin
        );
    }

    public void insertTimetableSlot(long facultyId, Map<String, Object> s) {
        jdbc.update(
                """
                INSERT INTO timetables (faculty_id, day_of_week, start_period, end_period, start_time,
                    end_time, periods_covered, subject_section, is_lab, room_no)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                facultyId,
                str(s, "day", "MON"),
                toInt(s.get("start_period")) != null ? toInt(s.get("start_period")) : 1,
                toInt(s.get("end_period")) != null ? toInt(s.get("end_period")) : 1,
                blankNull(s.get("start_time")),
                blankNull(s.get("end_time")),
                toInt(s.get("periods_covered")) != null ? toInt(s.get("periods_covered")) : 1,
                blankNull(s.get("subject_section")),
                Boolean.TRUE.equals(s.get("is_lab")),
                blankNull(s.get("room_no"))
        );
    }

    private Long resolveDbId(long idOrExternal) {
        List<Long> ids = jdbc.query(
                "SELECT id FROM faculty WHERE id = ? OR external_id = ? LIMIT 1",
                (rs, rn) -> rs.getLong("id"),
                idOrExternal, idOrExternal
        );
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Map<Long, List<Map<String, Object>>> loadAllSchedules() {
        Map<Long, List<Map<String, Object>>> map = new HashMap<>();
        jdbc.query(
                """
                SELECT faculty_id, day_of_week, start_period, end_period, start_time, end_time,
                       periods_covered, subject_section, is_lab, room_no
                FROM timetables
                ORDER BY FIELD(day_of_week,'MON','TUE','WED','THU','FRI','SAT'), start_period
                """,
                rs -> {
                    long fid = rs.getLong("faculty_id");
                    Map<String, Object> slot = new LinkedHashMap<>();
                    slot.put("day", rs.getString("day_of_week"));
                    slot.put("start_period", rs.getInt("start_period"));
                    slot.put("end_period", rs.getInt("end_period"));
                    slot.put("start_time", nullToEmpty(rs.getString("start_time")));
                    slot.put("end_time", nullToEmpty(rs.getString("end_time")));
                    slot.put("periods_covered", rs.getInt("periods_covered"));
                    slot.put("subject_section", nullToEmpty(rs.getString("subject_section")));
                    slot.put("is_lab", rs.getBoolean("is_lab"));
                    slot.put("room_no", nullToEmpty(rs.getString("room_no")));
                    map.computeIfAbsent(fid, k -> new ArrayList<>()).add(slot);
                }
        );
        return map;
    }

    private String nullToEmpty(String s) { return s == null ? "" : s; }
    private String blankNull(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }
    private String str(Map<String, Object> p, String key, String fallback) {
        Object v = p.get(key);
        if (v == null) return fallback;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? fallback : s;
    }
    private Integer toInt(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return (int) Math.round(Double.parseDouble(String.valueOf(o).trim())); }
        catch (NumberFormatException e) { return null; }
    }
}
