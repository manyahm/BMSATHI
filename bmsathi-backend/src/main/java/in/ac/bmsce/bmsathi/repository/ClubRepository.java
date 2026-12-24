package in.ac.bmsce.bmsathi.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ClubRepository {

    private final JdbcTemplate jdbc;

    public ClubRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countAll() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM clubs", Integer.class);
        return n == null ? 0 : n;
    }

    public List<Map<String, Object>> findAll() {
        Map<Long, List<Map<String, Object>>> coords = new HashMap<>();
        jdbc.query("SELECT club_id, name, role_title, email, phone, verification_status FROM club_coordinators", rs -> {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("name", rs.getString("name"));
            c.put("roleTitle", nullToEmpty(rs.getString("role_title")));
            c.put("email", nullToEmpty(rs.getString("email")));
            c.put("phone", nullToEmpty(rs.getString("phone")));
            c.put("verificationStatus", nullToEmpty(rs.getString("verification_status")));
            coords.computeIfAbsent(rs.getLong("club_id"), k -> new ArrayList<>()).add(c);
        });

        Map<Long, List<Map<String, Object>>> anns = new HashMap<>();
        jdbc.query("SELECT id, club_id, title, content, event_date FROM club_announcements ORDER BY id DESC", rs -> {
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("id", rs.getLong("id"));
            a.put("title", rs.getString("title"));
            a.put("content", rs.getString("content"));
            a.put("eventDate", rs.getDate("event_date") != null ? rs.getDate("event_date").toLocalDate().toString() : null);
            anns.computeIfAbsent(rs.getLong("club_id"), k -> new ArrayList<>()).add(a);
        });

        return jdbc.query(
                """
                SELECT c.id, c.sno, c.name, c.category, c.description, c.activities, c.instagram_link,
                       c.priority, c.review_notes, c.icon, c.status,
                       (SELECT COUNT(*) FROM club_members m WHERE m.club_id = c.id) AS member_count
                FROM clubs c
                ORDER BY CASE WHEN LOWER(COALESCE(c.priority,'')) = 'important' THEN 0 ELSE 1 END, c.name ASC
                """,
                (rs, rn) -> {
                    long id = rs.getLong("id");
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", id);
                    m.put("_id", id);
                    int sno = rs.getInt("sno");
                    m.put("sno", rs.wasNull() ? null : sno);
                    m.put("name", rs.getString("name"));
                    m.put("category", nullToEmpty(rs.getString("category")));
                    m.put("description", nullToEmpty(rs.getString("description")));
                    m.put("activities", nullToEmpty(rs.getString("activities")));
                    m.put("instagramLink", nullToEmpty(rs.getString("instagram_link")));
                    m.put("priority", nullToEmpty(rs.getString("priority")));
                    m.put("reviewNotes", nullToEmpty(rs.getString("review_notes")));
                    m.put("icon", rs.getString("icon"));
                    m.put("status", rs.getString("status"));
                    m.put("memberCount", rs.getInt("member_count"));
                    m.put("coordinators", coords.getOrDefault(id, List.of()));
                    m.put("announcements", anns.getOrDefault(id, List.of()));
                    return m;
                }
        );
    }

    public boolean existsByName(String name) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM clubs WHERE LOWER(name) = LOWER(?)", Integer.class, name);
        return n != null && n > 0;
    }

    public long insert(Map<String, Object> p) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO clubs (sno, name, category, description, activities, instagram_link, priority, review_notes, icon, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            Integer sno = toInt(p.get("sno"));
            if (sno != null) ps.setInt(1, sno); else ps.setNull(1, java.sql.Types.INTEGER);
            ps.setString(2, str(p, "name", ""));
            ps.setString(3, str(p, "category", "Student Club"));
            ps.setString(4, blankNull(p.get("description")));
            ps.setString(5, blankNull(p.get("activities")));
            ps.setString(6, blankNull(p.get("instagramLink")));
            ps.setString(7, blankNull(p.get("priority")));
            ps.setString(8, blankNull(p.get("reviewNotes")));
            ps.setString(9, str(p, "icon", "users"));
            ps.setString(10, str(p, "status", "active"));
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    /**
     * Fills ONLY blank/NULL metadata fields (priority, review_notes, description, instagram_link)
     * without ever overwriting existing valid data.
     */
    public int enrichMetadataIfBlank(String name, String priority, String reviewNotes,
                                     String description, String instagramLink) {
        String prio = blankNull(priority);
        String rev = blankNull(reviewNotes);
        String desc = blankNull(description);
        String ig = blankNull(instagramLink);
        if (prio == null && rev == null && desc == null && ig == null) return 0;
        return jdbc.update(
                """
                UPDATE clubs
                SET priority = CASE WHEN (priority IS NULL OR TRIM(priority) = '') AND ? IS NOT NULL THEN ? ELSE priority END,
                    review_notes = CASE WHEN (review_notes IS NULL OR TRIM(review_notes) = '') AND ? IS NOT NULL THEN ? ELSE review_notes END,
                    description = CASE WHEN (description IS NULL OR TRIM(description) = '') AND ? IS NOT NULL THEN ? ELSE description END,
                    instagram_link = CASE WHEN (instagram_link IS NULL OR TRIM(instagram_link) = '') AND ? IS NOT NULL THEN ? ELSE instagram_link END
                WHERE LOWER(name) = LOWER(?)
                  AND (
                    ((priority IS NULL OR TRIM(priority) = '') AND ? IS NOT NULL)
                    OR ((review_notes IS NULL OR TRIM(review_notes) = '') AND ? IS NOT NULL)
                    OR ((description IS NULL OR TRIM(description) = '') AND ? IS NOT NULL)
                    OR ((instagram_link IS NULL OR TRIM(instagram_link) = '') AND ? IS NOT NULL)
                  )
                """,
                prio, prio, rev, rev, desc, desc, ig, ig, name,
                prio, rev, desc, ig
        );
    }

    public int update(long id, Map<String, Object> p) {
        return jdbc.update(
                """
                UPDATE clubs SET name=?, category=?, description=?, activities=?, instagram_link=?, priority=?, review_notes=?, icon=?
                WHERE id=?
                """,
                str(p, "name", ""), str(p, "category", "Student Club"), blankNull(p.get("description")),
                blankNull(p.get("activities")), blankNull(p.get("instagramLink")),
                blankNull(p.get("priority")), blankNull(p.get("reviewNotes")),
                str(p, "icon", "users"), id
        );
    }

    public int delete(long id) {
        return jdbc.update("DELETE FROM clubs WHERE id = ?", id);
    }

    public void requestJoin(long clubId, long userId, String message) {
        jdbc.update(
                """
                INSERT INTO club_members (club_id, user_id, membership_status, message)
                VALUES (?, ?, 'requested', ?)
                ON DUPLICATE KEY UPDATE membership_status = 'requested', message = VALUES(message)
                """,
                clubId, userId, blankNull(message)
        );
    }

    public void leaveClub(long clubId, long userId) {
        jdbc.update("DELETE FROM club_members WHERE club_id = ? AND user_id = ?", clubId, userId);
    }

    public List<Long> findJoinedClubIds(long userId) {
        return jdbc.query(
                "SELECT club_id FROM club_members WHERE user_id = ?",
                (rs, rn) -> rs.getLong("club_id"),
                userId
        );
    }

    public void addAnnouncement(long clubId, String title, String content, String eventDate, Long userId) {
        java.sql.Date d = null;
        if (eventDate != null && !eventDate.isBlank()) {
            try { d = java.sql.Date.valueOf(eventDate.trim().substring(0, 10)); } catch (Exception ignored) {}
        }
        jdbc.update(
                "INSERT INTO club_announcements (club_id, title, content, event_date, created_by) VALUES (?, ?, ?, ?, ?)",
                clubId, title, content, d, userId
        );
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
