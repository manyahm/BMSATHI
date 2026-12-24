package in.ac.bmsce.bmsathi.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class CalendarRepository {

    private final JdbcTemplate jdbc;

    public CalendarRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countAll() {
        Integer ev = jdbc.queryForObject("SELECT COUNT(*) FROM academic_events", Integer.class);
        Integer h = jdbc.queryForObject("SELECT COUNT(*) FROM public_holidays", Integer.class);
        return (ev == null ? 0 : ev) + (h == null ? 0 : h);
    }

    public List<Map<String, Object>> findCombinedCalendar() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.addAll(findAcademicEvents());
        list.addAll(findPublicHolidays());
        list.sort(Comparator.comparing(
                m -> m.get("startDate") == null ? "9999-12-31" : String.valueOf(m.get("startDate"))
        ));
        return list;
    }

    public List<Map<String, Object>> findAcademicEvents() {
        return jdbc.query(
                """
                SELECT e.id, e.title, e.event_type, e.raw_type, e.applies_to, e.month_label, e.day_name,
                       e.days_text, e.start_date, e.end_date, e.original_date_text, e.note, e.undated,
                       (SELECT COUNT(*) FROM event_registrations r WHERE r.event_id = e.id) AS reg_count
                FROM academic_events e
                ORDER BY e.start_date IS NULL, e.start_date ASC, e.id ASC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    long id = rs.getLong("id");
                    m.put("id", id);
                    m.put("_id", id);
                    m.put("sourceTable", "academic_events");
                    m.put("title", rs.getString("title"));
                    m.put("type", rs.getString("event_type"));
                    m.put("rawType", rs.getString("raw_type"));
                    m.put("appliesTo", nullToEmpty(rs.getString("applies_to")));
                    m.put("month", nullToEmpty(rs.getString("month_label")));
                    m.put("day", nullToEmpty(rs.getString("day_name")));
                    m.put("days", nullToEmpty(rs.getString("days_text")));
                    Date sd = rs.getDate("start_date");
                    Date ed = rs.getDate("end_date");
                    m.put("startDate", sd != null ? sd.toLocalDate().toString() : null);
                    m.put("endDate", ed != null ? ed.toLocalDate().toString() : null);
                    m.put("originalDateText", nullToEmpty(rs.getString("original_date_text")));
                    m.put("note", nullToEmpty(rs.getString("note")));
                    m.put("undated", rs.getBoolean("undated"));
                    m.put("registrationCount", rs.getInt("reg_count"));
                    return m;
                }
        );
    }

    public List<Map<String, Object>> findPublicHolidays() {
        return jdbc.query(
                """
                SELECT id, title, holiday_date, end_date, day_name, month_label, days_text,
                       applies_to, original_date_text, note
                FROM public_holidays
                ORDER BY holiday_date IS NULL, holiday_date ASC, id ASC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    long id = rs.getLong("id");
                    m.put("id", id);
                    m.put("_id", "h-" + id);
                    m.put("sourceTable", "public_holidays");
                    m.put("title", rs.getString("title"));
                    m.put("type", "holiday");
                    m.put("rawType", "Public Holiday");
                    m.put("appliesTo", nullToEmpty(rs.getString("applies_to")));
                    m.put("month", nullToEmpty(rs.getString("month_label")));
                    m.put("day", nullToEmpty(rs.getString("day_name")));
                    m.put("days", nullToEmpty(rs.getString("days_text")));
                    Date sd = rs.getDate("holiday_date");
                    Date ed = rs.getDate("end_date");
                    m.put("startDate", sd != null ? sd.toLocalDate().toString() : null);
                    m.put("endDate", ed != null ? ed.toLocalDate().toString() : null);
                    m.put("originalDateText", nullToEmpty(rs.getString("original_date_text")));
                    m.put("note", nullToEmpty(rs.getString("note")));
                    m.put("undated", sd == null);
                    return m;
                }
        );
    }

    public boolean eventExists(String title, LocalDate startDate) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM academic_events WHERE LOWER(title) = LOWER(?) AND (start_date <=> ?)",
                Integer.class, title, startDate == null ? null : Date.valueOf(startDate)
        );
        return n != null && n > 0;
    }

    /**
     * Checks for an equivalent academic event taking applies_to into account, and tolerates
     * minor formatting differences like '(Tentative)' suffix or hyphen spacing.
     */
    public boolean eventExistsForGroup(String title, LocalDate startDate, String appliesTo, String originalDateText) {
        String normTitle = normalizeEventTitle(title);
        String normApplies = appliesTo == null ? "" : appliesTo.trim().toLowerCase();
        String normOrig = originalDateText == null ? "" : originalDateText.trim().toLowerCase().replaceAll("\\s+", " ");

        List<Map<String, Object>> existing = jdbc.query(
                "SELECT title, start_date, applies_to, original_date_text FROM academic_events",
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("title", rs.getString("title"));
                    Date d = rs.getDate("start_date");
                    m.put("startDate", d != null ? d.toLocalDate() : null);
                    m.put("appliesTo", rs.getString("applies_to"));
                    m.put("orig", rs.getString("original_date_text"));
                    return m;
                }
        );

        for (Map<String, Object> e : existing) {
            String et = normalizeEventTitle((String) e.get("title"));
            if (!et.equals(normTitle)) continue;

            LocalDate ed = (LocalDate) e.get("startDate");
            String ea = e.get("appliesTo") == null ? "" : String.valueOf(e.get("appliesTo")).trim().toLowerCase();
            String eo = e.get("orig") == null ? "" : String.valueOf(e.get("orig")).trim().toLowerCase().replaceAll("\\s+", " ");

            // Exact semester-group match (use equality / exact word boundary so "vii semester" never matches "i semester")
            boolean sameGroup = ea.equals(normApplies)
                    || (ea.contains("iii & v") && normApplies.contains("iii & v"))
                    || (ea.contains("i, iii & v") && (normApplies.equals("i semester") || normApplies.contains("iii & v")))
                    || (ea.equals("all") && !normApplies.isEmpty());

            // Both have exact dates -> match if same date and compatible group (or exact same date)
            if (startDate != null && ed != null) {
                if (startDate.equals(ed) && sameGroup) return true;
                continue;
            }
            // Neither has an exact date -> match only if same original text AND same/covering group
            if (startDate == null && ed == null) {
                if (sameGroup && (normOrig.isEmpty() || eo.equals(normOrig))) return true;
            }
            // One is undated (e.g., "3rd week of September" in new workbook) and the other has an estimated/tentative date
            // from the same semester group and same original date text
            if (startDate == null && ed != null && sameGroup && !normOrig.isEmpty() && eo.equals(normOrig)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeEventTitle(String s) {
        if (s == null) return "";
        return s.toLowerCase()
                .replace("(tentative)", "")
                .replaceAll("\\s*-\\s*", "-")
                .replaceAll("\\s*#\\s*", "#")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public boolean holidayExists(String title, LocalDate date) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM public_holidays WHERE LOWER(title) = LOWER(?) AND (holiday_date <=> ?)",
                Integer.class, title, date == null ? null : Date.valueOf(date)
        );
        return n != null && n > 0;
    }

    public long insertEvent(Map<String, Object> p) {
        LocalDate sd = parseDate(p.get("startDate"));
        LocalDate ed = parseDate(p.get("endDate"));
        if (ed == null) ed = sd;
        LocalDate finalEd = ed;
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO academic_events (title, event_type, raw_type, applies_to, month_label, day_name,
                        days_text, start_date, end_date, original_date_text, note, undated)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, str(p, "title", ""));
            ps.setString(2, str(p, "type", "event"));
            ps.setString(3, str(p, "rawType", "Academic Event"));
            ps.setString(4, str(p, "appliesTo", "All"));
            ps.setString(5, str(p, "month", ""));
            ps.setString(6, str(p, "day", ""));
            ps.setString(7, str(p, "days", ""));
            if (sd != null) ps.setDate(8, Date.valueOf(sd)); else ps.setNull(8, Types.DATE);
            if (finalEd != null) ps.setDate(9, Date.valueOf(finalEd)); else ps.setNull(9, Types.DATE);
            ps.setString(10, str(p, "originalDateText", ""));
            ps.setString(11, str(p, "note", ""));
            ps.setBoolean(12, sd == null);
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public long insertHoliday(Map<String, Object> p) {
        LocalDate sd = parseDate(p.get("startDate"));
        LocalDate ed = parseDate(p.get("endDate"));
        if (ed == null) ed = sd;
        LocalDate finalEd = ed;
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO public_holidays (title, holiday_date, end_date, day_name, month_label, days_text,
                        applies_to, original_date_text, note)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, str(p, "title", ""));
            if (sd != null) ps.setDate(2, Date.valueOf(sd)); else ps.setNull(2, Types.DATE);
            if (finalEd != null) ps.setDate(3, Date.valueOf(finalEd)); else ps.setNull(3, Types.DATE);
            ps.setString(4, str(p, "day", ""));
            ps.setString(5, str(p, "month", ""));
            ps.setString(6, str(p, "days", ""));
            ps.setString(7, str(p, "appliesTo", "All"));
            ps.setString(8, str(p, "originalDateText", ""));
            ps.setString(9, str(p, "note", ""));
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public int updateEntry(String rawId, Map<String, Object> p) {
        LocalDate sd = parseDate(p.get("startDate"));
        LocalDate ed = parseDate(p.get("endDate"));
        if (ed == null) ed = sd;
        if (rawId.startsWith("h-")) {
            long id = Long.parseLong(rawId.substring(2));
            return jdbc.update(
                    """
                    UPDATE public_holidays SET title=?, holiday_date=?, end_date=?, applies_to=?, note=?
                    WHERE id=?
                    """,
                    str(p, "title", ""), sd == null ? null : Date.valueOf(sd), ed == null ? null : Date.valueOf(ed),
                    str(p, "appliesTo", "All"), str(p, "note", ""), id
            );
        }
        long id = Long.parseLong(rawId);
        return jdbc.update(
                """
                UPDATE academic_events SET title=?, event_type=?, raw_type=?, start_date=?, end_date=?,
                    applies_to=?, note=?, undated=?
                WHERE id=?
                """,
                str(p, "title", ""), str(p, "type", "event"), str(p, "rawType", "Academic Event"),
                sd == null ? null : Date.valueOf(sd), ed == null ? null : Date.valueOf(ed),
                str(p, "appliesTo", "All"), str(p, "note", ""), sd == null, id
        );
    }

    public int deleteEntry(String rawId) {
        if (rawId.startsWith("h-")) {
            return jdbc.update("DELETE FROM public_holidays WHERE id = ?", Long.parseLong(rawId.substring(2)));
        }
        return jdbc.update("DELETE FROM academic_events WHERE id = ?", Long.parseLong(rawId));
    }

    public void registerForEvent(long eventId, long userId) {
        jdbc.update(
                """
                INSERT INTO event_registrations (event_id, user_id, status)
                VALUES (?, ?, 'registered')
                ON DUPLICATE KEY UPDATE status = 'registered'
                """,
                eventId, userId
        );
    }

    public void unregisterFromEvent(long eventId, long userId) {
        jdbc.update("DELETE FROM event_registrations WHERE event_id = ? AND user_id = ?", eventId, userId);
    }

    public List<Long> findRegisteredEventIds(long userId) {
        return jdbc.query(
                "SELECT event_id FROM event_registrations WHERE user_id = ?",
                (rs, rn) -> rs.getLong("event_id"),
                userId
        );
    }

    private LocalDate parseDate(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return LocalDate.parse(String.valueOf(o).trim().substring(0, 10)); }
        catch (Exception e) { return null; }
    }

    private String nullToEmpty(String s) { return s == null ? "" : s; }
    private String str(Map<String, Object> p, String key, String fallback) {
        Object v = p.get(key);
        if (v == null) return fallback;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? fallback : s;
    }
}
