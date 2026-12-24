package in.ac.bmsce.bmsathi.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.Optional;

@Repository
public class ChatRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    public ChatRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long createConversation(Long userId, String clientKey, String title) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO chatbot_conversations (user_id, client_key, title) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            if (userId != null) ps.setLong(1, userId); else ps.setNull(1, Types.BIGINT);
            ps.setString(2, clientKey);
            ps.setString(3, title.length() > 180 ? title.substring(0, 180) : title);
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public void appendMessage(long conversationId, String role, String content, Object links,
                              Object mapHighlights, Object sources, String providerMode) {
        jdbc.update(
                """
                INSERT INTO chatbot_messages (conversation_id, role, content, links_json, map_highlights_json, sources_json, provider_mode)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                conversationId, role, content, toJson(links), toJson(mapHighlights), toJson(sources), providerMode
        );
        jdbc.update("UPDATE chatbot_conversations SET updated_at = CURRENT_TIMESTAMP WHERE id = ?", conversationId);
    }

    public List<Map<String, Object>> findConversationsByUser(long userId) {
        return jdbc.query(
                """
                SELECT c.id, c.title, c.updated_at,
                       (SELECT COUNT(*) FROM chatbot_messages m WHERE m.conversation_id = c.id) AS msg_count,
                       (SELECT m.content FROM chatbot_messages m WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1) AS preview
                FROM chatbot_conversations c
                WHERE c.user_id = ?
                ORDER BY c.updated_at DESC
                LIMIT 30
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", String.valueOf(rs.getLong("id")));
                    m.put("title", rs.getString("title"));
                    m.put("updatedAt", rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toInstant().toString() : null);
                    m.put("messageCount", rs.getInt("msg_count"));
                    String prev = rs.getString("preview");
                    m.put("preview", prev == null ? "" : prev.substring(0, Math.min(90, prev.length())));
                    return m;
                },
                userId
        );
    }

    public Optional<Map<String, Object>> findConversationOwned(long conversationId, long userId) {
        List<Map<String, Object>> convs = jdbc.query(
                "SELECT id, title, updated_at FROM chatbot_conversations WHERE id = ? AND user_id = ?",
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", String.valueOf(rs.getLong("id")));
                    m.put("title", rs.getString("title"));
                    m.put("updatedAt", rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toInstant().toString() : null);
                    return m;
                },
                conversationId, userId
        );
        if (convs.isEmpty()) return Optional.empty();
        Map<String, Object> conv = convs.get(0);
        conv.put("messages", findMessages(conversationId));
        return Optional.of(conv);
    }

    public List<Map<String, Object>> findMessages(long conversationId) {
        return jdbc.query(
                """
                SELECT id, role, content, links_json, map_highlights_json, sources_json, provider_mode, created_at
                FROM chatbot_messages WHERE conversation_id = ? ORDER BY id ASC
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("_id", rs.getLong("id"));
                    m.put("role", rs.getString("role"));
                    m.put("text", rs.getString("content"));
                    m.put("links", fromJson(rs.getString("links_json")));
                    m.put("mapHighlights", fromJson(rs.getString("map_highlights_json")));
                    m.put("sources", fromJson(rs.getString("sources_json")));
                    m.put("providerMode", rs.getString("provider_mode"));
                    m.put("createdAt", rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toInstant().toString() : null);
                    return m;
                },
                conversationId
        );
    }

    public int deleteConversationOwned(long conversationId, long userId) {
        return jdbc.update("DELETE FROM chatbot_conversations WHERE id = ? AND user_id = ?", conversationId, userId);
    }

    private String toJson(Object obj) {
        if (obj == null) return "[]";
        try { return mapper.writeValueAsString(obj); }
        catch (Exception e) { return "[]"; }
    }

    private List<Object> fromJson(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return mapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return List.of(); }
    }
}
