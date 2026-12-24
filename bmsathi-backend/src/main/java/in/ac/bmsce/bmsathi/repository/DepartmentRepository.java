package in.ac.bmsce.bmsathi.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class DepartmentRepository {

    private final JdbcTemplate jdbc;

    public DepartmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> findAll() {
        return jdbc.query(
                "SELECT id, code, name, description, created_at FROM departments ORDER BY name ASC",
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    long id = rs.getLong("id");
                    m.put("id", id);
                    m.put("_id", id);
                    m.put("code", rs.getString("code"));
                    m.put("name", rs.getString("name"));
                    m.put("description", rs.getString("description") == null ? "" : rs.getString("description"));
                    return m;
                }
        );
    }

    public long insert(String code, String name, String description) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO departments (code, name, description) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, code.trim().toUpperCase());
            ps.setString(2, name.trim());
            ps.setString(3, description);
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public int update(long id, String code, String name, String description) {
        return jdbc.update(
                "UPDATE departments SET code = ?, name = ?, description = ? WHERE id = ?",
                code.trim().toUpperCase(), name.trim(), description, id
        );
    }

    public int delete(long id) {
        return jdbc.update("DELETE FROM departments WHERE id = ?", id);
    }
}
