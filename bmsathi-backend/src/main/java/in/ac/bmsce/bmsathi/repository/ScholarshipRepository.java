package in.ac.bmsce.bmsathi.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ScholarshipRepository {

    private final JdbcTemplate jdbc;

    public ScholarshipRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countAll() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM scholarships", Integer.class);
        return n == null ? 0 : n;
    }

    public List<Map<String, Object>> findAll() {
        Map<Long, List<String>> docsMap = new HashMap<>();
        jdbc.query("SELECT scholarship_id, document_name FROM scholarship_documents ORDER BY id ASC", rs -> {
            docsMap.computeIfAbsent(rs.getLong("scholarship_id"), k -> new ArrayList<>())
                    .add(rs.getString("document_name"));
        });

        return jdbc.query(
                """
                SELECT s.id, s.sno, s.name, s.category, s.scholarship_kind, s.provider, s.scholarship_type,
                       s.amount, s.start_date_text, s.last_date_text, s.parsed_deadline, s.status,
                       s.application_link, s.notification_link, s.renewal_available, s.priority_tier,
                       s.scope, s.verification_status, s.verified_by, s.date_last_verified,
                       e.admission_type, e.eligible_student_category, e.gender_criteria,
                       e.income_limit, e.other_criteria
                FROM scholarships s
                LEFT JOIN scholarship_eligibility e ON e.scholarship_id = s.id
                ORDER BY COALESCE(s.sno, 999), s.id ASC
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
                    m.put("type", rs.getString("scholarship_kind"));
                    m.put("provider", nullToEmpty(rs.getString("provider")));
                    m.put("scholarshipType", nullToEmpty(rs.getString("scholarship_type")));
                    m.put("admissionType", nullToEmpty(rs.getString("admission_type")));
                    m.put("eligibleCategory", nullToEmpty(rs.getString("eligible_student_category")));
                    m.put("genderCriteria", nullToEmpty(rs.getString("gender_criteria")));
                    m.put("incomeLimit", nullToEmpty(rs.getString("income_limit")));
                    m.put("eligibility", nullToEmpty(rs.getString("other_criteria")));
                    m.put("amount", nullToEmpty(rs.getString("amount")));
                    m.put("startDate", nullToEmpty(rs.getString("start_date_text")));
                    m.put("lastDate", nullToEmpty(rs.getString("last_date_text")));
                    Date pd = rs.getDate("parsed_deadline");
                    m.put("parsedDeadline", pd != null ? pd.toLocalDate().toString() : null);
                    m.put("status", rs.getString("status"));
                    m.put("documents", docsMap.getOrDefault(id, List.of()));
                    m.put("applicationLink", nullToEmpty(rs.getString("application_link")));
                    m.put("notificationLink", nullToEmpty(rs.getString("notification_link")));
                    m.put("renewalAvailable", nullToEmpty(rs.getString("renewal_available")));
                    m.put("priorityTier", nullToEmpty(rs.getString("priority_tier")));
                    m.put("scope", nullToEmpty(rs.getString("scope")));
                    m.put("verificationStatus", nullToEmpty(rs.getString("verification_status")));
                    m.put("verifiedBy", nullToEmpty(rs.getString("verified_by")));
                    m.put("dateLastVerified", nullToEmpty(rs.getString("date_last_verified")));
                    return m;
                }
        );
    }

    public boolean existsByName(String name) {
        if (name == null || name.isBlank()) return false;
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM scholarships WHERE LOWER(TRIM(name)) = LOWER(TRIM(?))",
                Integer.class,
                name.trim()
        );
        return n != null && n > 0;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public long insert(Map<String, Object> p) {
        String kind = str(p, "type", "government").toLowerCase().contains("private") ? "private" : "government";
        String cat = str(p, "category", kind.equals("private") ? "Private" : "Government");
        LocalDate parsed = parseDate(p.get("parsedDeadline"));

        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO scholarships (sno, name, category, scholarship_kind, provider, scholarship_type,
                        amount, start_date_text, last_date_text, parsed_deadline, status, application_link,
                        notification_link, renewal_available, priority_tier, scope, verification_status,
                        verified_by, date_last_verified)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS
            );
            Integer sno = toInt(p.get("sno"));
            if (sno != null) ps.setInt(1, sno); else ps.setNull(1, Types.INTEGER);
            ps.setString(2, str(p, "name", ""));
            ps.setString(3, cat);
            ps.setString(4, kind);
            ps.setString(5, blankNull(p.get("provider")));
            ps.setString(6, blankNull(p.get("scholarshipType")));
            ps.setString(7, blankNull(p.get("amount")));
            ps.setString(8, blankNull(p.get("startDate")));
            ps.setString(9, blankNull(p.get("lastDate")));
            if (parsed != null) ps.setDate(10, Date.valueOf(parsed)); else ps.setNull(10, Types.DATE);
            ps.setString(11, str(p, "status", "check-portal"));
            ps.setString(12, blankNull(p.get("applicationLink")));
            ps.setString(13, blankNull(p.get("notificationLink")));
            ps.setString(14, blankNull(p.get("renewalAvailable")));
            ps.setString(15, blankNull(p.get("priorityTier")));
            ps.setString(16, blankNull(p.get("scope")));
            ps.setString(17, blankNull(p.get("verificationStatus")));
            ps.setString(18, blankNull(p.get("verifiedBy")));
            ps.setString(19, blankNull(p.get("dateLastVerified")));
            return ps;
        }, kh);

        if (kh.getKey() == null) {
            throw new IllegalStateException("Failed to retrieve generated key after inserting scholarship: " + str(p, "name", ""));
        }
        long id = kh.getKey().longValue();
        upsertEligibility(id, p);
        Object docs = p.get("documents");
        if (docs instanceof List<?> list) {
            replaceDocuments(id, (List<String>) list);
        }
        return id;
    }

    public int update(long id, Map<String, Object> p) {
        String kind = str(p, "type", "government").toLowerCase().contains("private") ? "private" : "government";
        String cat = str(p, "category", kind.equals("private") ? "Private" : "Government");
        LocalDate parsed = parseDate(p.get("parsedDeadline"));
        int n = jdbc.update(
                """
                UPDATE scholarships
                SET name=?, category=?, scholarship_kind=?, provider=?, amount=?, last_date_text=?,
                    parsed_deadline=?, status=?, application_link=?, notification_link=?
                WHERE id=?
                """,
                str(p, "name", ""), cat, kind, blankNull(p.get("provider")), blankNull(p.get("amount")),
                blankNull(p.get("lastDate")), parsed == null ? null : Date.valueOf(parsed),
                str(p, "status", "check-portal"), blankNull(p.get("applicationLink")),
                blankNull(p.get("notificationLink")), id
        );
        if (n > 0) upsertEligibility(id, p);
        return n;
    }

    public int delete(long id) {
        return jdbc.update("DELETE FROM scholarships WHERE id = ?", id);
    }

    private void upsertEligibility(long scholarshipId, Map<String, Object> p) {
        jdbc.update(
                """
                INSERT INTO scholarship_eligibility (scholarship_id, admission_type, eligible_student_category,
                    gender_criteria, income_limit, other_criteria)
                VALUES (?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  admission_type = VALUES(admission_type),
                  eligible_student_category = VALUES(eligible_student_category),
                  gender_criteria = VALUES(gender_criteria),
                  income_limit = VALUES(income_limit),
                  other_criteria = VALUES(other_criteria)
                """,
                scholarshipId, blankNull(p.get("admissionType")), blankNull(p.get("eligibleCategory")),
                blankNull(p.get("genderCriteria")), blankNull(p.get("incomeLimit")), blankNull(p.get("eligibility"))
        );
    }

    private void replaceDocuments(long scholarshipId, List<String> docs) {
        jdbc.update("DELETE FROM scholarship_documents WHERE scholarship_id = ?", scholarshipId);
        for (String d : docs) {
            if (d != null && !d.isBlank()) {
                jdbc.update("INSERT INTO scholarship_documents (scholarship_id, document_name) VALUES (?, ?)",
                        scholarshipId, d.trim().length() > 250 ? d.trim().substring(0, 250) : d.trim());
            }
        }
    }

    private LocalDate parseDate(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return LocalDate.parse(String.valueOf(o).trim().substring(0, 10)); }
        catch (Exception e) { return null; }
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
