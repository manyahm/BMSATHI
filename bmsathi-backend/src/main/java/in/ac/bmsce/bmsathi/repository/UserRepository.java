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
import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Map<String, Object>> findByEmail(String email) {
        List<Map<String, Object>> rows = jdbc.query(
                """
                SELECT u.id, u.name, u.email, u.password_hash, r.name AS role_name,
                       u.department_name, u.semester, u.usn, u.bio, u.created_at, u.updated_at
                FROM users u
                JOIN roles r ON r.id = u.role_id
                WHERE LOWER(u.email) = LOWER(?)
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("name", rs.getString("name"));
                    m.put("email", rs.getString("email"));
                    m.put("passwordHash", rs.getString("password_hash"));
                    m.put("role", rs.getString("role_name").toLowerCase());
                    m.put("department", nullToEmpty(rs.getString("department_name")));
                    int sem = rs.getInt("semester");
                    m.put("semester", rs.wasNull() ? null : sem);
                    m.put("usn", nullToEmpty(rs.getString("usn")));
                    m.put("bio", nullToEmpty(rs.getString("bio")));
                    m.put("createdAt", rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toInstant().toString() : null);
                    m.put("updatedAt", rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toInstant().toString() : null);
                    return m;
                },
                email
        );
        return rows.stream().findFirst();
    }

    public Optional<Map<String, Object>> findById(long id) {
        List<Map<String, Object>> rows = jdbc.query(
                """
                SELECT u.id, u.name, u.email, r.name AS role_name,
                       u.department_name, u.semester, u.usn, u.bio, u.created_at, u.updated_at
                FROM users u
                JOIN roles r ON r.id = u.role_id
                WHERE u.id = ?
                """,
                (rs, rn) -> mapSafeUser(rs),
                id
        );
        return rows.stream().findFirst();
    }

    public List<Map<String, Object>> findAllSafe() {
        return jdbc.query(
                """
                SELECT u.id, u.name, u.email, r.name AS role_name,
                       u.department_name, u.semester, u.usn, u.bio, u.created_at, u.updated_at
                FROM users u
                JOIN roles r ON r.id = u.role_id
                ORDER BY u.created_at DESC
                """,
                (rs, rn) -> mapSafeUser(rs)
        );
    }

    public int countAll() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        return n == null ? 0 : n;
    }

    public int getRoleId(String roleName) {
        Integer id = jdbc.queryForObject(
                "SELECT id FROM roles WHERE UPPER(name) = UPPER(?)",
                Integer.class,
                roleName
        );
        return id == null ? 1 : id;
    }

    public long insertUser(String name, String email, String passwordHash, String roleName,
                           String department, Integer semester, String usn) {
        int roleId = getRoleId(roleName);
        Long deptId = findDepartmentIdByName(department);
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO users (name, email, password_hash, role_id, department_id, department_name, semester, usn)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, passwordHash);
            ps.setInt(4, roleId);
            if (deptId != null) ps.setLong(5, deptId); else ps.setNull(5, Types.INTEGER);
            if (department != null && !department.isBlank()) ps.setString(6, department.trim()); else ps.setNull(6, Types.VARCHAR);
            if (semester != null) ps.setInt(7, semester); else ps.setNull(7, Types.TINYINT);
            if (usn != null && !usn.isBlank()) ps.setString(8, usn.trim()); else ps.setNull(8, Types.VARCHAR);
            return ps;
        }, kh);
        return kh.getKey() != null ? kh.getKey().longValue() : -1L;
    }

    public void updateProfile(long userId, String name, String department, Integer semester, String usn, String bio) {
        Long deptId = findDepartmentIdByName(department);
        jdbc.update(
                """
                UPDATE users
                SET name = COALESCE(NULLIF(?, ''), name),
                    department_id = ?,
                    department_name = ?,
                    semester = ?,
                    usn = ?,
                    bio = ?
                WHERE id = ?
                """,
                name == null ? "" : name.trim(),
                deptId,
                (department == null || department.isBlank()) ? null : department.trim(),
                semester,
                (usn == null || usn.isBlank()) ? null : usn.trim(),
                (bio == null || bio.isBlank()) ? null : bio.trim(),
                userId
        );
    }

    public int updateRole(long userId, String roleName) {
        int roleId = getRoleId(roleName);
        return jdbc.update("UPDATE users SET role_id = ? WHERE id = ?", roleId, userId);
    }

    public int deleteUser(long userId) {
        return jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }

    private Long findDepartmentIdByName(String department) {
        if (department == null || department.isBlank()) return null;
        List<Long> ids = jdbc.query(
                "SELECT id FROM departments WHERE LOWER(name) = LOWER(?) OR LOWER(code) = LOWER(?) LIMIT 1",
                (rs, rn) -> rs.getLong("id"),
                department.trim(), department.trim()
        );
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Map<String, Object> mapSafeUser(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        long id = rs.getLong("id");
        m.put("id", String.valueOf(id));
        m.put("_id", id);
        m.put("name", rs.getString("name"));
        m.put("email", rs.getString("email"));
        m.put("role", rs.getString("role_name").toLowerCase());
        m.put("department", nullToEmpty(rs.getString("department_name")));
        int sem = rs.getInt("semester");
        m.put("semester", rs.wasNull() ? null : sem);
        m.put("usn", nullToEmpty(rs.getString("usn")));
        m.put("bio", nullToEmpty(rs.getString("bio")));
        m.put("createdAt", rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toInstant().toString() : null);
        m.put("updatedAt", rs.getTimestamp("updated_at") != null ? rs.getTimestamp("updated_at").toInstant().toString() : null);
        return m;
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
