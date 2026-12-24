package in.ac.bmsce.bmsathi.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class AcademicRepository {

    private final JdbcTemplate jdbc;

    public AcademicRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> findAllSemesters() {
        return jdbc.query(
                "SELECT id, group_key, group_name, year_no, semester_no, cycle, frontend_tab, total_credits_printed FROM semesters ORDER BY id ASC",
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getInt("id"));
                    m.put("groupKey", rs.getString("group_key"));
                    m.put("group", rs.getString("group_name"));
                    int y = rs.getInt("year_no");
                    m.put("year", rs.wasNull() ? null : y);
                    int sem = rs.getInt("semester_no");
                    m.put("semester", rs.wasNull() ? null : sem);
                    m.put("cycle", nullToEmpty(rs.getString("cycle")));
                    m.put("frontendTab", nullToEmpty(rs.getString("frontend_tab")));
                    return m;
                }
        );
    }

    public int countSubjects() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM subjects", Integer.class);
        return n == null ? 0 : n;
    }

    public int countStudyMaterials() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM study_materials", Integer.class);
        return n == null ? 0 : n;
    }

    public List<Map<String, Object>> findAllSubjects() {
        return jdbc.query(
                """
                SELECT id, group_key, group_name, year_no, semester_no, cycle, frontend_tab,
                       sno, slot_key, course_code, course_name, note, credits, category,
                       course_type, non_credit, lateral_entry_only, updated_at
                FROM subjects
                ORDER BY COALESCE(year_no, 9), COALESCE(semester_no, 0), group_key, COALESCE(sno, 999), id
                """,
                (rs, rn) -> mapSubject(rs)
        );
    }

    public List<Map<String, Object>> findAllElectiveOptions() {
        return jdbc.query(
                """
                SELECT id, slot_key, group_key, elective_slot, selection_rule, option_no,
                       spec_key, specialization, option_code, option_name, remarks
                FROM elective_options
                ORDER BY slot_key, COALESCE(option_no, 999), id
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("slotKey", nullToEmpty(rs.getString("slot_key")));
                    m.put("groupKey", nullToEmpty(rs.getString("group_key")));
                    m.put("electiveSlot", nullToEmpty(rs.getString("elective_slot")));
                    m.put("selectionRule", nullToEmpty(rs.getString("selection_rule")));
                    int optNo = rs.getInt("option_no");
                    m.put("optionNo", rs.wasNull() ? null : optNo);
                    m.put("spec", nullToEmpty(rs.getString("spec_key")));
                    m.put("specialization", nullToEmpty(rs.getString("specialization")));
                    m.put("optionCode", nullToEmpty(rs.getString("option_code")));
                    m.put("optionName", nullToEmpty(rs.getString("option_name")));
                    m.put("remarks", nullToEmpty(rs.getString("remarks")));
                    return m;
                }
        );
    }

    public List<Map<String, Object>> findAllSpecializations() {
        return jdbc.query(
                "SELECT id, spec_key, name FROM specializations ORDER BY spec_key",
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getInt("id"));
                    m.put("key", rs.getString("spec_key"));
                    m.put("specialization", rs.getString("name"));
                    return m;
                }
        );
    }

    public long insertSubject(Map<String, Object> p) {
        String groupKey = str(p, "groupKey", "sem-3");
        Integer semId = findSemesterId(groupKey);
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO subjects (semester_id, group_key, group_name, year_no, semester_no, cycle,
                        frontend_tab, sno, slot_key, course_code, course_name, note, credits, category,
                        course_type, non_credit, lateral_entry_only)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            setNullableInt(ps, 1, semId);
            ps.setString(2, groupKey);
            ps.setString(3, str(p, "group", groupKey));
            setNullableInt(ps, 4, toInt(p.get("year")));
            setNullableInt(ps, 5, toInt(p.get("semester")));
            ps.setString(6, blankNull(p.get("cycle")));
            ps.setString(7, blankNull(p.get("frontendTab")));
            setNullableInt(ps, 8, toInt(p.get("sno")));
            ps.setString(9, blankNull(p.get("slotKey")));
            ps.setString(10, blankNull(p.get("courseCode")));
            ps.setString(11, str(p, "courseName", ""));
            ps.setString(12, blankNull(p.get("note")));
            ps.setDouble(13, toDouble(p.get("credits"), 0));
            ps.setString(14, blankNull(p.get("category")));
            ps.setString(15, str(p, "type", "core"));
            ps.setBoolean(16, Boolean.TRUE.equals(p.get("nonCredit")));
            ps.setBoolean(17, Boolean.TRUE.equals(p.get("lateralEntryOnly")));
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public int updateSubject(long id, Map<String, Object> p) {
        String groupKey = str(p, "groupKey", "sem-3");
        Integer semId = findSemesterId(groupKey);
        return jdbc.update(
                """
                UPDATE subjects
                SET semester_id = ?, group_key = ?, group_name = ?, year_no = ?, semester_no = ?,
                    cycle = ?, frontend_tab = ?, course_code = ?, course_name = ?, note = ?,
                    credits = ?, category = ?, course_type = ?, non_credit = ?, lateral_entry_only = ?
                WHERE id = ?
                """,
                semId, groupKey, str(p, "group", groupKey), toInt(p.get("year")), toInt(p.get("semester")),
                blankNull(p.get("cycle")), blankNull(p.get("frontendTab")),
                blankNull(p.get("courseCode")), str(p, "courseName", ""), blankNull(p.get("note")),
                toDouble(p.get("credits"), 0), blankNull(p.get("category")), str(p, "type", "core"),
                Boolean.TRUE.equals(p.get("nonCredit")), Boolean.TRUE.equals(p.get("lateralEntryOnly")), id
        );
    }

    public int deleteSubject(long id) {
        return jdbc.update("DELETE FROM subjects WHERE id = ?", id);
    }

    public void upsertSpecialization(String key, String name) {
        jdbc.update(
                "INSERT INTO specializations (spec_key, name) VALUES (?, ?) ON DUPLICATE KEY UPDATE name = VALUES(name)",
                key, name
        );
    }

    public boolean subjectExists(String groupKey, String courseCode, String courseName, String slotKey) {
        Integer n = jdbc.queryForObject(
                """
                SELECT COUNT(*) FROM subjects
                WHERE group_key = ?
                  AND LOWER(COALESCE(course_code,'')) = LOWER(COALESCE(?,''))
                  AND LOWER(course_name) = LOWER(?)
                  AND LOWER(COALESCE(slot_key,'')) = LOWER(COALESCE(?,''))
                """,
                Integer.class, groupKey, courseCode, courseName, slotKey
        );
        return n != null && n > 0;
    }

    public boolean electiveOptionExists(String slotKey, String optionCode, String optionName) {
        Integer n = jdbc.queryForObject(
                """
                SELECT COUNT(*) FROM elective_options
                WHERE slot_key = ?
                  AND LOWER(COALESCE(option_code,'')) = LOWER(COALESCE(?,''))
                  AND LOWER(COALESCE(option_name,'')) = LOWER(COALESCE(?,''))
                """,
                Integer.class, slotKey, optionCode, optionName
        );
        return n != null && n > 0;
    }

    public void insertElectiveOption(Map<String, Object> p) {
        jdbc.update(
                """
                INSERT INTO elective_options (slot_key, group_key, elective_slot, selection_rule, option_no,
                    spec_key, specialization, option_code, option_name, remarks)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                blankNull(p.get("slotKey")), blankNull(p.get("groupKey")), blankNull(p.get("electiveSlot")),
                blankNull(p.get("selectionRule")), toInt(p.get("optionNo")), blankNull(p.get("spec")),
                blankNull(p.get("specialization")), blankNull(p.get("optionCode")),
                blankNull(p.get("optionName")), blankNull(p.get("remarks"))
        );
    }

    public List<Map<String, Object>> findAllStudyMaterials() {
        return jdbc.query(
                """
                SELECT id, title, description, url, material_type, subject_code, semester_no, sort_order, updated_at
                FROM study_materials
                ORDER BY sort_order ASC, id ASC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    long id = rs.getLong("id");
                    m.put("id", id);
                    m.put("_id", id);
                    m.put("name", rs.getString("title"));
                    m.put("title", rs.getString("title"));
                    m.put("blurb", nullToEmpty(rs.getString("description")));
                    m.put("description", nullToEmpty(rs.getString("description")));
                    m.put("url", rs.getString("url"));
                    m.put("materialType", nullToEmpty(rs.getString("material_type")));
                    m.put("subjectCode", nullToEmpty(rs.getString("subject_code")));
                    int sem = rs.getInt("semester_no");
                    m.put("semester", rs.wasNull() ? null : sem);
                    m.put("order", rs.getInt("sort_order"));
                    return m;
                }
        );
    }

    public long insertStudyMaterial(Map<String, Object> p, Long userId) {
        String title = str(p, "name", str(p, "title", ""));
        String desc = str(p, "blurb", str(p, "description", ""));
        String url = str(p, "url", "#");
        int order = toInt(p.get("order")) != null ? toInt(p.get("order")) : 4;
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO study_materials (title, description, url, material_type, subject_code, semester_no, sort_order, created_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, title);
            ps.setString(2, desc);
            ps.setString(3, url);
            ps.setString(4, str(p, "materialType", "portal"));
            ps.setString(5, blankNull(p.get("subjectCode")));
            setNullableInt(ps, 6, toInt(p.get("semester")));
            ps.setInt(7, order);
            if (userId != null) ps.setLong(8, userId); else ps.setNull(8, Types.BIGINT);
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public int updateStudyMaterial(long id, Map<String, Object> p) {
        String title = str(p, "name", str(p, "title", ""));
        String desc = str(p, "blurb", str(p, "description", ""));
        String url = str(p, "url", "#");
        int order = toInt(p.get("order")) != null ? toInt(p.get("order")) : 1;
        return jdbc.update(
                """
                UPDATE study_materials
                SET title = ?, description = ?, url = ?, material_type = ?, subject_code = ?, semester_no = ?, sort_order = ?
                WHERE id = ?
                """,
                title, desc, url, str(p, "materialType", "portal"),
                blankNull(p.get("subjectCode")), toInt(p.get("semester")), order, id
        );
    }

    public int deleteStudyMaterial(long id) {
        return jdbc.update("DELETE FROM study_materials WHERE id = ?", id);
    }

    private Integer findSemesterId(String groupKey) {
        List<Integer> ids = jdbc.query(
                "SELECT id FROM semesters WHERE group_key = ? LIMIT 1",
                (rs, rn) -> rs.getInt("id"),
                groupKey
        );
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Map<String, Object> mapSubject(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        long id = rs.getLong("id");
        m.put("id", id);
        m.put("_id", id);
        m.put("groupKey", rs.getString("group_key"));
        m.put("group", rs.getString("group_name"));
        int y = rs.getInt("year_no");
        m.put("year", rs.wasNull() ? null : y);
        int s = rs.getInt("semester_no");
        m.put("semester", rs.wasNull() ? null : s);
        m.put("cycle", nullToEmpty(rs.getString("cycle")));
        m.put("frontendTab", nullToEmpty(rs.getString("frontend_tab")));
        int sno = rs.getInt("sno");
        m.put("sno", rs.wasNull() ? null : sno);
        m.put("slotKey", nullToEmpty(rs.getString("slot_key")));
        m.put("courseCode", nullToEmpty(rs.getString("course_code")));
        m.put("courseName", rs.getString("course_name"));
        m.put("note", nullToEmpty(rs.getString("note")));
        m.put("credits", rs.getDouble("credits"));
        m.put("category", nullToEmpty(rs.getString("category")));
        m.put("type", rs.getString("course_type"));
        m.put("nonCredit", rs.getBoolean("non_credit"));
        m.put("lateralEntryOnly", rs.getBoolean("lateral_entry_only"));
        return m;
    }

    private void setNullableInt(PreparedStatement ps, int idx, Integer val) throws java.sql.SQLException {
        if (val == null) ps.setNull(idx, Types.INTEGER); else ps.setInt(idx, val);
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
    private double toDouble(Object o, double fallback) {
        if (o == null || String.valueOf(o).isBlank()) return fallback;
        try { return Double.parseDouble(String.valueOf(o).trim()); }
        catch (NumberFormatException e) { return fallback; }
    }
}
