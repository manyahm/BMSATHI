package in.ac.bmsce.bmsathi.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ImportLogRepository {

    private final JdbcTemplate jdbc;

    public ImportLogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void log(String fileName, String fileType, int found, int imported,
                    int duplicates, int invalid, int needsReview, String errorsText, String importedBy) {
        jdbc.update(
                """
                INSERT INTO import_logs (file_name, file_type, records_found, records_imported,
                    duplicates_skipped, invalid_records, needs_review, errors_text, imported_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                fileName, fileType, found, imported, duplicates, invalid, needsReview, errorsText, importedBy
        );
    }

    public List<Map<String, Object>> findRecent() {
        return jdbc.query(
                """
                SELECT id, file_name, file_type, records_found, records_imported, duplicates_skipped,
                       invalid_records, needs_review, errors_text, imported_by, imported_at
                FROM import_logs ORDER BY imported_at DESC LIMIT 50
                """,
                (rs, rn) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("fileName", rs.getString("file_name"));
                    m.put("fileType", rs.getString("file_type"));
                    m.put("recordsFound", rs.getInt("records_found"));
                    m.put("recordsImported", rs.getInt("records_imported"));
                    m.put("duplicatesSkipped", rs.getInt("duplicates_skipped"));
                    m.put("invalidRecords", rs.getInt("invalid_records"));
                    m.put("needsReview", rs.getInt("needs_review"));
                    m.put("errors", rs.getString("errors_text") == null ? "" : rs.getString("errors_text"));
                    m.put("importedBy", rs.getString("imported_by") == null ? "" : rs.getString("imported_by"));
                    m.put("importedAt", rs.getTimestamp("imported_at") != null ? rs.getTimestamp("imported_at").toInstant().toString() : null);
                    return m;
                }
        );
    }
}
