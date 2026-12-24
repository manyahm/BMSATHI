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
public class NoticeRepository {

    private final JdbcTemplate jdbc;

    public NoticeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countNotices() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM notices", Integer.class);
        return n == null ? 0 : n;
    }

    public int countKnowledge() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM web_knowledge", Integer.class);
        return n == null ? 0 : n;
    }

    public List<Map<String, Object>> findAllNotices() {
        return jdbc.query(
                """
                SELECT id, title, content, url, category, source_type, author_email, is_pinned, created_at, updated_at
                FROM notices
                ORDER BY is_pinned DESC, updated_at DESC, id DESC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    long id = rs.getLong("id");
                    m.put("id", id);
                    m.put("_id", id);
                    m.put("title", rs.getString("title"));
                    m.put("content", rs.getString("content"));
                    m.put("url", rs.getString("url") == null ? "" : rs.getString("url"));
                    m.put("category", rs.getString("category"));
                    m.put("sourceType", rs.getString("source_type"));
                    m.put("author", rs.getString("author_email") == null ? "" : rs.getString("author_email"));
                    m.put("isPinned", rs.getBoolean("is_pinned"));
                    m.put("updatedAt", rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toInstant().toString() : null);
                    return m;
                }
        );
    }

    public long insertNotice(String title, String content, String url, String category, String authorEmail, Long userId) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO notices (title, content, url, category, source_type, author_email, created_by)
                    VALUES (?, ?, ?, ?, 'admin-note', ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, title.trim());
            ps.setString(2, content.trim());
            ps.setString(3, (url == null || url.isBlank()) ? "https://bmsce.ac.in/" : url.trim());
            ps.setString(4, (category == null || category.isBlank()) ? "general" : category.trim());
            ps.setString(5, authorEmail);
            if (userId != null) ps.setLong(6, userId); else ps.setNull(6, Types.BIGINT);
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public int deleteNotice(long id) {
        return jdbc.update("DELETE FROM notices WHERE id = ?", id);
    }

    public List<Map<String, Object>> findAllWebKnowledge(boolean includeContent) {
        String cols = includeContent ? "id, url, title, content, source_type, updated_at" : "id, url, title, source_type, updated_at";
        return jdbc.query(
                "SELECT " + cols + " FROM web_knowledge ORDER BY updated_at DESC",
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("_id", "wk-" + rs.getLong("id"));
                    m.put("url", rs.getString("url"));
                    m.put("title", rs.getString("title"));
                    if (includeContent) m.put("content", rs.getString("content"));
                    m.put("sourceType", rs.getString("source_type"));
                    m.put("updatedAt", rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toInstant().toString() : null);
                    return m;
                }
        );
    }

    public void upsertWebKnowledge(String url, String title, String content) {
        jdbc.update(
                """
                INSERT INTO web_knowledge (url, title, content, source_type)
                VALUES (?, ?, ?, 'official-web')
                ON DUPLICATE KEY UPDATE
                  title = VALUES(title),
                  content = VALUES(content),
                  updated_at = CURRENT_TIMESTAMP
                """,
                url, title, content
        );
    }

    public int deleteWebKnowledge(long id) {
        return jdbc.update("DELETE FROM web_knowledge WHERE id = ?", id);
    }
}
